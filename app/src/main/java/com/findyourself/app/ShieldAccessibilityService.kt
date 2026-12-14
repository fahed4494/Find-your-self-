package com.findyourself.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * On-device Accessibility shield — the main protection layer.
 *
 * Detection (conservative allowlist, throttled, text checked in memory
 * against hashes and discarded; nothing recorded or transmitted):
 *  - Tapping a Reels/Shorts entry, or a Reels/Shorts player surface in
 *    Instagram/Facebook/YouTube; TikTok's short-video feed.
 *  - Blocked pornographic terms entered in an identifiable search or
 *    browser address field (see [SearchContext]), blocked immediately
 *    before results/site names/images can appear. Normal search stays
 *    available. Typing in chats, DMs, comments, or any normal composer
 *    never triggers, and ordinary visible chat/feed text is not scanned:
 *    the shield does not monitor words everywhere.
 *  - Strict-mode tamper guard: while strict mode is active, system
 *    screens that would uninstall/deactivate/disable Find Your Self are
 *    blocked. Other apps install/delete normally.
 *
 * Automatic Private DNS setup: after the user taps "Activate protection"
 * and grants Accessibility, this service transparently drives the system
 * Private DNS settings UI (selects the provider-hostname option, types
 * the filtered hostname internally, saves) and verifies the result via
 * LinkProperties. The hostname is never shown for manual copy/paste.
 */
class ShieldAccessibilityService : AccessibilityService() {

    private lateinit var store: Store
    private var lastScanMs: Long = 0L
    private var lastBlockMs: Long = 0L
    private var lastDnsActionMs: Long = 0L
    private var dnsScrollAttempts: Int = 0
    private var dnsSaveClickedAtMs: Long = 0L
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        store = Store(this)
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (!::store.isInitialized) store = Store(this)

        // Automatic Private DNS configuration in system Settings.
        if (store.dnsAutoPending && isSettingsPackage(pkg)) {
            handleDnsAutomation(event)
            return
        }
        // Strict-mode tamper guard on system/package-installer screens.
        if (store.isStrictActive(System.currentTimeMillis()) &&
            (isSettingsPackage(pkg) || pkg in INSTALLER_PACKAGES)
        ) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            ) {
                checkTamper()
            }
            return
        }
        if (pkg !in WATCHED_PACKAGES) return
        // Segmented "Pause" really pauses the shield (strict mode overrides).
        if (store.protectionMode == "pause" &&
            !store.isStrictActive(System.currentTimeMillis()) &&
            !Profiles.effective(store).focusSessionActive) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockMs < BLOCK_COOLDOWN_MS) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (Profiles.effective(store).blockReels && isReelsEntry(pkg, event)) block()
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                if (Profiles.effective(store).blockKeywords) {
                    checkSearchFieldText(pkg, event)
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (now - lastScanMs < SCAN_THROTTLE_MS) return
                lastScanMs = now
                scanWindow(pkg)
            }
        }
    }

    // ---------- Shield detection ----------

    /**
     * Keyword check for a text-change event. Only an identifiable
     * search/address field is checked (see [SearchContext]); chat,
     * DM, comment, and other composer typing is ignored entirely.
     * Without a source node the field cannot be identified as search,
     * so nothing is blocked.
     */
    private fun checkSearchFieldText(pkg: String, event: AccessibilityEvent) {
        val source = event.source ?: return
        try {
            if (!SearchContext.isSearchContext(fieldOf(pkg, source))) return
            val typed = (event.text.joinToString(" ") + " " +
                (source.text?.toString() ?: "")).trim()
            if (typed.isNotBlank() &&
                (Blocklist.textContainsBlocked(typed, store.personalHashes) ||
                    Blocklist.textContainsBlocked(
                        SearchContext.percentDecode(typed), store.personalHashes
                    ))
            ) block()
        } finally {
            source.recycle()
        }
    }

    private fun fieldOf(pkg: String, node: AccessibilityNodeInfo) =
        SearchContext.Field(
            packageName = pkg,
            hintText = node.hintText?.toString(),
            contentDescription = node.contentDescription?.toString(),
            viewIdResourceName = node.viewIdResourceName,
            className = node.className?.toString(),
            isEditable = node.isEditable
        )

    /**
     * On window changes, check only identifiable search/address
     * fields themselves (browser omnibox, Google Search box, or an
     * in-app search field still showing the query on a results
     * screen), so a submitted pornographic query, a porn-site URL,
     * or an image-search URL for a blocked term (tbm=isch, udm=2,
     * /images/search, ...) is caught as early as Accessibility
     * allows — including tapping Images after a blocked search.
     * Page, feed, and chat text is never scanned for keywords; the
     * filtered Private DNS / SafeSearch layer covers site loading.
     */
    private fun checkSearchFieldsInWindow(pkg: String, root: AccessibilityNodeInfo) {
        if (pkg !in SearchContext.SEARCHABLE_PACKAGES) return
        if (searchFieldContainsBlocked(pkg, root, depth = 0)) block()
    }

    private fun searchFieldContainsBlocked(
        pkg: String,
        node: AccessibilityNodeInfo,
        depth: Int
    ): Boolean {
        if (depth > MAX_DEPTH) return false
        if (SearchContext.isSearchContext(fieldOf(pkg, node))) {
            val text = node.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                val candidates = listOfNotNull(
                    text,
                    SearchContext.percentDecode(text),
                    // Image-search URL: check its decoded query even
                    // when the term is percent-encoded in the address.
                    if (SearchContext.isBrowserOrGoogleSearch(pkg)) {
                        SearchContext.imageSearchQuery(text)
                    } else null,
                    if (SearchContext.isBrowserOrGoogleSearch(pkg)) {
                        SearchContext.extractQueryParameter(text)
                    } else null
                )
                if (candidates.any {
                        Blocklist.textContainsBlocked(it, store.personalHashes)
                    }
                ) return true
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                if (searchFieldContainsBlocked(pkg, child, depth + 1)) return true
            } finally {
                child.recycle()
            }
        }
        return false
    }

    private fun isReelsEntry(pkg: String, event: AccessibilityEvent): Boolean {
        if (pkg !in REELS_PACKAGES) return false
        val label = (event.text.joinToString(" ") + " " +
            (event.contentDescription?.toString() ?: "")).lowercase().trim()
        return REELS_LABELS.any {
            label == it || label.startsWith("$it ") || label.startsWith("$it,")
        }
    }

    private fun scanWindow(pkg: String) {
        val root = rootInActiveWindow ?: return
        try {
            val eff = Profiles.effective(store)
            // Focus session / daily limit: risky apps blocked entirely.
            if (eff.blockApps && pkg in RISKY_PACKAGES &&
                (eff.focusSessionActive ||
                    UsageInsights.dailyLimitReached(this, eff.dailyLimitMinutes))
            ) {
                block()
                return
            }
            if (eff.blockReels && pkg in TIKTOK_PACKAGES) {
                block()
                return
            }
            // No general visible-text keyword scan: chat/feed/page text
            // is not monitored. View ids are collected only to spot a
            // Reels/Shorts player surface.
            val viewIds = mutableListOf<String>()
            collectViewIds(root, viewIds, depth = 0)

            if (eff.blockReels && pkg in REELS_PACKAGES && looksLikeReelsPlayer(viewIds)) {
                block()
                return
            }
            if (eff.blockKeywords) {
                checkSearchFieldsInWindow(pkg, root)
            }
        } finally {
            root.recycle()
        }
    }

    private fun looksLikeReelsPlayer(viewIds: List<String>): Boolean {
        val joined = viewIds.joinToString(" ").lowercase()
        return REELS_VIEW_ID_HINTS.any { it in joined }
    }

    private fun collectViewIds(
        node: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        depth: Int
    ) {
        if (depth > MAX_DEPTH || viewIds.size > MAX_TEXTS) return
        node.viewIdResourceName?.let { viewIds.add(it) }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                collectViewIds(child, viewIds, depth + 1)
            } finally {
                child.recycle()
            }
        }
    }

    private fun collect(
        node: AccessibilityNodeInfo,
        texts: MutableList<String>,
        viewIds: MutableList<String>,
        depth: Int
    ) {
        if (depth > MAX_DEPTH || texts.size > MAX_TEXTS) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
            ?.let { texts.add(it) }
        node.viewIdResourceName?.let { viewIds.add(it) }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                collect(child, texts, viewIds, depth + 1)
            } finally {
                child.recycle()
            }
        }
    }

    private fun block() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockMs < BLOCK_COOLDOWN_MS) return
        lastBlockMs = now
        store.blockCount = store.blockCount + 1
        performGlobalAction(GLOBAL_ACTION_BACK)
        val intent = Intent(this, BlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    // ---------- Strict-mode tamper guard ----------
    private fun checkTamper() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastScanMs < SCAN_THROTTLE_MS) return
        lastScanMs = now
        val root = rootInActiveWindow ?: return
        try {
            val texts = mutableListOf<String>()
            val viewIds = mutableListOf<String>()
            collect(root, texts, viewIds, depth = 0)
            val joined = texts.joinToString("\n").lowercase()
            val mentionsUs = "find your self" in joined ||
                DisguiseManager.labelFor(store.disguise).lowercase() in joined
            if (!mentionsUs) return
            val dangerous = TAMPER_LABELS.any { it in joined }
            if (dangerous) block()
        } finally {
            root.recycle()
        }
    }

    // ---------- Automatic Private DNS setup ----------
    private fun isSettingsPackage(pkg: String): Boolean =
        pkg == "com.android.settings" || pkg.endsWith(".settings") ||
            pkg.contains("settings", ignoreCase = true)

    private fun handleDnsAutomation(event: AccessibilityEvent) {
        val nowMs = System.currentTimeMillis()
        if (ProtectionSetup.privateDnsConfigured(this)) {
            finishDnsAutomation(success = true)
            return
        }
        if (nowMs > store.dnsAutoDeadlineMs) {
            finishDnsAutomation(success = false)
            return
        }
        // After Save, give the system a moment, then verify.
        if (dnsSaveClickedAtMs > 0L) {
            handler.postDelayed({
                if (store.dnsAutoPending) {
                    if (ProtectionSetup.privateDnsConfigured(this)) {
                        finishDnsAutomation(success = true)
                    } else if (System.currentTimeMillis() > store.dnsAutoDeadlineMs) {
                        finishDnsAutomation(success = false)
                    }
                }
            }, 1800)
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastDnsActionMs < DNS_ACTION_THROTTLE_MS) return

        val root = rootInActiveWindow ?: return
        try {
            val nodes = mutableListOf<AccessibilityNodeInfo>()
            collectNodes(root, nodes, depth = 0)

            // 1) Hostname field visible -> type the filtered hostname, save.
            val editable = nodes.firstOrNull { it.isEditable && it.isVisibleToUser }
            if (editable != null) {
                lastDnsActionMs = now
                val current = editable.text?.toString() ?: ""
                if (!current.equals(ProtectionSetup.FILTERED_DNS_HOST, ignoreCase = true)) {
                    editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                    val args = Bundle().apply {
                        putCharSequence(
                            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            ProtectionSetup.FILTERED_DNS_HOST
                        )
                    }
                    editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                }
                val save = findNode(nodes, SAVE_LABELS)
                handler.postDelayed({
                    val freshRoot = rootInActiveWindow
                    if (freshRoot != null) {
                        try {
                            val fresh = mutableListOf<AccessibilityNodeInfo>()
                            collectNodes(freshRoot, fresh, depth = 0)
                            val saveNode = findNode(fresh, SAVE_LABELS) ?: save
                            if (saveNode != null && clickNode(saveNode)) {
                                dnsSaveClickedAtMs = System.currentTimeMillis()
                            }
                            fresh.forEach { runCatching { it.recycle() } }
                        } finally {
                            freshRoot.recycle()
                        }
                    }
                }, 600)
                nodes.forEach { runCatching { it.recycle() } }
                return
            }

            // 2) "Private DNS provider hostname" option -> select it.
            val hostnameOption = findNode(nodes, HOSTNAME_OPTION_LABELS)
            if (hostnameOption != null) {
                lastDnsActionMs = now
                clickNode(hostnameOption)
                nodes.forEach { runCatching { it.recycle() } }
                return
            }

            // 3) "Private DNS" row -> open it.
            val privateDnsRow = findNode(nodes, PRIVATE_DNS_LABELS)
            if (privateDnsRow != null) {
                lastDnsActionMs = now
                clickNode(privateDnsRow)
                nodes.forEach { runCatching { it.recycle() } }
                return
            }

            // 4) "More connection settings" (Samsung) -> open, else scroll.
            val more = findNode(nodes, MORE_CONNECTION_LABELS)
            if (more != null) {
                lastDnsActionMs = now
                clickNode(more)
                nodes.forEach { runCatching { it.recycle() } }
                return
            }
            if (dnsScrollAttempts < MAX_DNS_SCROLLS) {
                val scrollable = nodes.firstOrNull {
                    it.isScrollable && it.isVisibleToUser
                }
                if (scrollable != null) {
                    lastDnsActionMs = now
                    dnsScrollAttempts++
                    scrollable.performAction(
                        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    )
                }
            }
            nodes.forEach { runCatching { it.recycle() } }
        } finally {
            root.recycle()
        }
    }

    private fun finishDnsAutomation(success: Boolean) {
        store.dnsAutoPending = false
        store.dnsAutoStatus = if (success) "done" else "failed"
        dnsSaveClickedAtMs = 0L
        dnsScrollAttempts = 0
        L10n.toast(
            this,
            if (success) "تم تفعيل حظر المواقع تلقائيًا ✓"
            else "تعذّر الإعداد التلقائي — افتح التطبيق وحاول مرة أخرى",
            Toast.LENGTH_LONG
        )
        // Return to the app so the setup flow can continue/finish.
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_PROTECT, true)
        }
        startActivity(intent)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > MAX_DEPTH || out.size > 500) return
        out.add(AccessibilityNodeInfo.obtain(node))
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                collectNodes(child, out, depth + 1)
            } finally {
                child.recycle()
            }
        }
    }

    private fun nodeLabel(node: AccessibilityNodeInfo): String =
        ((node.text?.toString() ?: "") + " " +
            (node.contentDescription?.toString() ?: "")).lowercase().trim()

    private fun findNode(
        nodes: List<AccessibilityNodeInfo>,
        labels: List<String>
    ): AccessibilityNodeInfo? {
        // Exact-ish match first, then contains.
        nodes.firstOrNull { node ->
            val label = nodeLabel(node)
            node.isVisibleToUser && labels.any { label == it }
        }?.let { return it }
        return nodes.firstOrNull { node ->
            val label = nodeLabel(node)
            node.isVisibleToUser && labels.any { it in label }
        }
    }

    /** Clicks the node, a clickable ancestor, or taps its centre. */
    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(node)
        var hops = 0
        while (current != null && hops < 6) {
            if (current.isClickable &&
                current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) {
                current.recycle()
                return true
            }
            val parent = current.parent
            current.recycle()
            current = parent
            hops++
        }
        current?.recycle()
        // Gesture fallback: tap the node's centre.
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.width() <= 0 || bounds.height() <= 0) return false
        val path = Path().apply {
            moveTo(bounds.centerX().toFloat(), bounds.centerY().toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        private const val SCAN_THROTTLE_MS = 700L
        private const val BLOCK_COOLDOWN_MS = 8_000L
        private const val DNS_ACTION_THROTTLE_MS = 900L
        private const val MAX_DNS_SCROLLS = 6
        private const val MAX_DEPTH = 14
        private const val MAX_TEXTS = 300

        private val REELS_LABELS = listOf(
            "reels", "shorts", "ريلز", "شورتس", "مقاطع قصيرة"
        )
        private val REELS_VIEW_ID_HINTS = listOf(
            "reel_recycler", "reels_recycler", "reel_viewer", "reels_viewer",
            "shorts_recycler", "shorts_player", "clips_viewer", "clips_tab"
        )
        private val TAMPER_LABELS = listOf(
            "uninstall", "إلغاء التثبيت", "حذف التطبيق", "desinstalar",
            "force stop", "إيقاف إجباري", "forzar detención",
            "deactivate", "إلغاء التفعيل", "desactivar",
            "device admin", "مسؤول الجهاز", "administrador del dispositivo",
            "accessibility", "إمكانية الوصول", "accesibilidad",
            "clear data", "مسح البيانات", "borrar datos"
        )
        private val PRIVATE_DNS_LABELS = listOf(
            "private dns", "dns الخاص", "dns privado"
        )
        private val HOSTNAME_OPTION_LABELS = listOf(
            "private dns provider hostname",
            "اسم مضيف مزود dns الخاص",
            "اسم مضيف مزود private dns",
            "nombre de host del proveedor de dns privado",
            "provider hostname", "اسم المضيف"
        )
        private val MORE_CONNECTION_LABELS = listOf(
            "more connection settings",
            "المزيد من إعدادات الاتصال",
            "más ajustes de conexión",
            "more connections", "اتصالات أخرى"
        )
        private val SAVE_LABELS = listOf("save", "حفظ", "guardar", "ok", "موافق")

        private val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill"
        )
        private val REELS_PACKAGES = setOf(
            "com.instagram.android", "com.facebook.katana", "com.facebook.lite",
            "com.google.android.youtube"
        ) + TIKTOK_PACKAGES
        private val RISKY_PACKAGES = Content.RISKY_APPS.map { it.first }.toSet()
        private val INSTALLER_PACKAGES = setOf(
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )
        // WhatsApp is deliberately absent: chat typing is never
        // keyword-checked. Discord/Snapchat remain only so focus
        // sessions / daily limits can block the app as a whole;
        // SearchContext excludes them from keyword checks.
        private val WATCHED_PACKAGES = REELS_PACKAGES + setOf(
            "com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
            "com.microsoft.emmx", "com.sec.android.app.sbrowser",
            "com.opera.browser", "com.opera.mini.native",
            "com.google.android.googlequicksearchbox",
            "org.telegram.messenger", "org.telegram.plus", "tw.nekomimi.nekogram",
            "com.twitter.android", "com.reddit.frontpage",
            "com.discord", "com.snapchat.android", "com.pinterest"
        )
    }
}
