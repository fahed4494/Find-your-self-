package com.findyourself.app

import android.app.Activity
import android.app.AppOpsManager
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.ImageView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var content: LinearLayout
    private lateinit var navRow: LinearLayout
    private var rootView: LinearLayout? = null
    private var ambientView: AmbientView? = null
    private var headerView: LinearLayout? = null
    private var headerStatusView: TextView? = null
    private var headerTitleView: TextView? = null
    private var drawerScrim: View? = null
    private var drawerPanel: LinearLayout? = null
    private var drawerOpen = false
    private var edgeDownX = -1f
    private var section: String = SECTION_HOME
    private val handler = Handler(Looper.getMainLooper())
    private var urgeEndMs: Long = 0L
    private var urgeTimerView: TextView? = null

    private val accent: Int get() = store.accentColor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        if (store.pinEnabled && !intent.getBooleanExtra(EXTRA_UNLOCKED, false)) {
            startActivity(Intent(this, PinActivity::class.java))
            finish()
            return
        }
        RefreshRate.requestHighest(this)
        store.ensureStreakStarted(System.currentTimeMillis())
        store.refreshBestStreak(System.currentTimeMillis())
        if (intent.getBooleanExtra(EXTRA_OPEN_TASKS, false)) section = SECTION_TASKS
        if (intent.getBooleanExtra(EXTRA_OPEN_PROTECT, false)) section = SECTION_PROTECT
        if (!store.onboarded) section = SECTION_ONBOARD
        if ((store.appGuardEnabled && store.guardedPackages.isNotEmpty()) || store.nightGuardEnabled || store.focusUntilMs > System.currentTimeMillis()) {
            try { AppGuardService.start(this) } catch (_: Exception) { }
        }
        Ui.applyTheme(this, store.themeMode, store.appearanceStyle)
        buildShell()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized) {
            handleSetupReturn()
            render()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS && store.setupInProgress) {
            store.setupPendingStep = ""
            if (!ProtectionSetup.notificationsGranted(this)) {
                store.setupSkippedSteps =
                    store.setupSkippedSteps + ProtectionSetup.Step.NOTIFICATIONS.name
            }
            advanceSetup()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------- Shell ----------
    private fun buildShell() {
        val frame = android.widget.FrameLayout(this)
        ambientView = AmbientView(this).apply {
            accent = this@MainActivity.accent
            paper = Ui.PAPER
            dark = Ui.dark
        }
        frame.addView(ambientView, android.widget.FrameLayout.LayoutParams(-1, -1))
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        frame.addView(root, android.widget.FrameLayout.LayoutParams(-1, -1))
        rootView = root
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.gradient(accent, 0, this@MainActivity)
            setPadding(dp(20), dp(18), dp(20), dp(14))
        }
        headerView = header
        val headerRow = Ui.row(this)
        headerRow.addView(NavIconView(this, "menu").apply {
            color = Color.WHITE
            contentDescription = t("فتح القائمة", "Open menu", "Abrir menú")
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            isClickable = true
            setOnClickListener { openDrawer() }
        })
        headerTitleView = TextView(this).apply {
            text = "Find Your Self"
            textSize = 17f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) }
        }
        headerRow.addView(headerTitleView)
        header.addView(headerRow)
        headerStatusView = TextView(this).apply {
            text = "خطوة ثابتة كل يوم"
            textSize = 12.5f
            setTextColor(0xFFD8E6DD.toInt())
        }
        header.addView(headerStatusView)
        root.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        scroll.addView(content)
        root.addView(scroll)

        navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Ui.CARD)
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        // Floating bottom navigation pill
        navRow.background = Ui.rounded(
            android.graphics.Color.argb(if (Ui.dark) 235 else 248,
                android.graphics.Color.red(Ui.CARD),
                android.graphics.Color.green(Ui.CARD),
                android.graphics.Color.blue(Ui.CARD)),
            28, this, Ui.LINE)
        navRow.elevation = dp(10).toFloat()
        navRow.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(14); marginEnd = dp(14); bottomMargin = dp(12)
        }
        root.addView(navRow)
        // Side drawer overlay (custom, dependency-free): scrim + panel
        // sliding from the start edge, so RTL opens from the right.
        drawerScrim = View(this).apply {
            setBackgroundColor(0x99000000.toInt())
            visibility = View.GONE
            alpha = 0f
            setOnClickListener { closeDrawer() }
        }
        frame.addView(drawerScrim, android.widget.FrameLayout.LayoutParams(-1, -1))
        val screenW = resources.displayMetrics.widthPixels
        drawerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(18).toFloat()
            visibility = View.GONE
        }
        frame.addView(drawerPanel, android.widget.FrameLayout.LayoutParams(
            minOf(dp(322), (screenW * 0.86f).toInt()), -1, Gravity.START))
        setContentView(frame)
    }

    private fun renderNav() {
        navRow.removeAllViews()
        val items = listOf(
            Triple(SECTION_HOME, "home", t("الرئيسية", "Home", "Inicio")),
            Triple(SECTION_PROTECT, "shield", t("الحماية", "Protection", "Protección")),
            Triple(SECTION_TASKS, "checklist", t("المهام", "Tasks", "Tareas")),
            Triple(SECTION_PROGRESS, "chart", t("تقدمي", "Progress", "Progreso")),
            Triple(SECTION_SETTINGS, "gear", t("الإعدادات", "Settings", "Ajustes"))
        )
        for ((key, icon, label) in items) {
            val selected = parentSection(section) == key
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(6), dp(2), dp(6))
                background = if (selected) Ui.gradient(accent, 18, this@MainActivity)
                    else Ui.rounded(Color.TRANSPARENT, 18, this@MainActivity)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(3); marginEnd = dp(3)
                }
                isClickable = true
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    section = key
                    render()
                }
            }
            item.addView(NavIconView(this, icon).apply {
                color = if (selected) Color.WHITE else Ui.MUTED
                layoutParams = LinearLayout.LayoutParams(dp(23), dp(23)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            })
            item.addView(TextView(this).apply {
                text = label; textSize = 10f; gravity = Gravity.CENTER
                setTextColor(if (selected) Color.WHITE else Ui.MUTED)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            })
            navRow.addView(item)
        }
    }

    private fun render() {
        Ui.applyTheme(this, store.themeMode, store.appearanceStyle)
        ambientView?.apply {
            accent = this@MainActivity.accent
            paper = Ui.PAPER
            dark = Ui.dark
            glowColor = Ui.style.glow
            patternAlpha = Ui.style.patternAlpha
            invalidate()
        }
        headerView?.background = Ui.gradient(accent, 0, this)
        headerStatusView?.text = when {
            store.isStrictActive(System.currentTimeMillis()) -> "الوضع الصارم مفعّل • خطوة ثابتة كل يوم"
            accessibilityEnabled() && ProtectionSetup.privateDnsConfigured(this) ->
                "الحماية مفعّلة ✓ • خطوة ثابتة كل يوم"
            accessibilityEnabled() -> "درع الحماية يعمل • خطوة ثابتة كل يوم"
            else -> "خطوة ثابتة كل يوم"
        }
        handler.removeCallbacksAndMessages(null)
        urgeTimerView = null
        headerTitleView?.text = sectionTitle(section)
        rootView?.layoutDirection =
            if (isRtl()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        buildDrawer()
        renderNav()
        content.removeAllViews()
        content.alpha = 0f
        content.translationY = dp(14).toFloat()
        content.animate().alpha(1f).translationY(0f).setDuration(260).start()
        when (section) {
            SECTION_TASKS -> renderTasks()
            SECTION_PROTECT -> renderProtectionIndex()
            SECTION_SETTINGS -> renderSettingsIndex()
            SECTION_URGE -> renderUrge()
            SECTION_ONBOARD -> renderOnboarding()
            SECTION_PROGRESS -> renderProgress()
            SECTION_WHY -> renderWhy()
            in PROTECT_SUBS -> renderProtection(section.removePrefix("protect_"))
            "settings_permissions" -> renderProtection("permissions")
            in SETTINGS_SUBS -> renderSettings(section.removePrefix("settings_"))
            else -> renderHome()
        }
        // Whole-app language: translate shell + content + drawer at once.
        window.decorView.let { L10n.applyTree(it) }
        // Drawer must slide from the start edge for the chosen language.
        (drawerPanel?.layoutParams as? android.widget.FrameLayout.LayoutParams)?.let {
            it.gravity = if (isRtl()) Gravity.RIGHT else Gravity.LEFT
            drawerPanel?.layoutParams = it
        }
    }

    // ---------- Home ----------
    private fun renderHome() {
        val now = System.currentTimeMillis()
        val streak = Counter.streakDays(store.streakStartMs, now)
        val total = store.totalCleanDays + streak
        val best = maxOf(store.bestStreakDays, streak)
        val next = Counter.nextMilestone(streak)

        val hero = Ui.card(this)
        hero.gravity = Gravity.CENTER_HORIZONTAL
        hero.addView(RingClockView(this).apply {
            startMs = store.streakStartMs
            accent = this@MainActivity.accent
            nextMilestoneDays = next ?: 90
            inkColor = Ui.INK
            mutedColor = Ui.MUTED
            trackColor = Ui.LINE
            layoutParams = LinearLayout.LayoutParams(dp(280), dp(280)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        })
        val startText = SimpleDateFormat("d MMMM yyyy, h:mm a", L10n.locale(this))
            .format(Date(store.streakStartMs))
        hero.addView(Ui.body(this,
            "بدأت في $startText  •  مجموع أيامك النظيفة: $total  •  أفضل سلسلة: $best",
            14f, Ui.MUTED))
        if (next != null) {
            hero.addView(Ui.body(this, "الهدف القادم: $next يوم (تبقّى ${next - streak})", 14f, Ui.MUTED))
            hero.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = next
                progress = streak.toInt().coerceAtMost(next)
                progressTintList = android.content.res.ColorStateList.valueOf(accent)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Ui.LINE)
            })
        }
        val ninety = (streak.toFloat() / 90f).coerceIn(0f, 1f)
        hero.addView(Ui.body(this, "تقدمك نحو ٩٠ يومًا: ${(ninety * 100).toInt()}٪", 14f, accent))
        hero.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 90
            progress = streak.toInt().coerceAtMost(90)
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Ui.LINE)
        })
        val milestoneRow = Ui.row(this)
        milestoneRow.gravity = Gravity.CENTER
        listOf(7, 30, 90).forEach { goal ->
            milestoneRow.addView(TextView(this).apply {
                text = if (streak >= goal) "🏆 $goal" else "🎯 $goal"
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (streak >= goal) Color.WHITE else Ui.MUTED)
                background = if (streak >= goal) Ui.gradient(0xFFB8860B.toInt(), 999, this@MainActivity)
                    else Ui.rounded(Ui.CARD, 999, this@MainActivity, Ui.LINE)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    marginStart = dp(4); marginEnd = dp(4)
                }
            })
        }
        hero.addView(milestoneRow)
        hero.addView(Ui.ghostButton(this, "✏️ تعديل يوم ووقت البداية") { pickStartDateTime() })
        content.addView(hero)

        // Segmented modes (StopScroll-inspired): three separate cards,
        // center "حظر" raised with white background + red prohibition icon.
        val segmented = Ui.row(this)
        segmented.gravity = Gravity.BOTTOM
        data class SegMode(val mode: String, val icon: String, val label: String)
        listOf(
            SegMode("pause", "pause", "إيقاف مؤقت"),
            SegMode("block", "prohibition", "حظر"),
            SegMode("timer", "stopwatch", "مؤقت")
        ).forEach { segMode ->
            val selected = store.protectionMode == segMode.mode ||
                (segMode.mode == "block" && store.protectionMode == "guard")
            val isCenter = segMode.mode == "block"
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = when {
                    selected && isCenter -> Ui.rounded(Color.WHITE, 20, this@MainActivity, Ui.LINE)
                    selected -> Ui.gradient(accent, 20, this@MainActivity)
                    else -> Ui.rounded(if (Ui.dark) 0xFF1C1C21.toInt() else Ui.CARD,
                        20, this@MainActivity, Ui.LINE)
                }
                elevation = dp(if (selected) 8 else 2).toFloat()
                setPadding(dp(6), dp(if (isCenter) 18 else 12), dp(6), dp(if (isCenter) 18 else 12))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4)
                    if (!isCenter) bottomMargin = dp(6)
                }
                isClickable = true
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    }.start()
                    val strictActive = store.isStrictActive(System.currentTimeMillis())
                    when (segMode.mode) {
                        "timer" -> section = SECTION_URGE
                        "pause" -> {
                            if (strictActive) {
                                L10n.toast(this@MainActivity,
                                    "لا يمكن الإيقاف أثناء الوضع الصارم", Toast.LENGTH_LONG)
                                return@setOnClickListener
                            }
                            store.protectionMode = "pause"
                            if (!store.nightGuardEnabled && store.focusUntilMs <= System.currentTimeMillis()) {
                                try { AppGuardService.stop(this@MainActivity) } catch (_: Exception) { }
                            }
                            L10n.toast(this@MainActivity,
                                "الحماية متوقفة مؤقتًا — اضغط حظر لإعادة تفعيلها", Toast.LENGTH_LONG)
                        }
                        else -> {
                            store.protectionMode = "block"
                            if (store.appGuardEnabled || store.nightGuardEnabled) {
                                try { AppGuardService.start(this@MainActivity) } catch (_: Exception) { }
                            }
                            if (!accessibilityEnabled()) {
                                L10n.toast(this@MainActivity,
                                    "فعّل الحماية ليبدأ حظر الريلز والكلمات", Toast.LENGTH_LONG)
                                section = SECTION_PROTECT
                            }
                        }
                    }
                    render()
                }
            }
            card.addView(NavIconView(this, segMode.icon).apply {
                color = when {
                    isCenter -> 0xFFE53935.toInt()
                    selected -> Color.WHITE
                    else -> Ui.MUTED
                }
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            })
            card.addView(TextView(this).apply {
                text = segMode.label
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(when {
                    selected && isCenter -> 0xFF111111.toInt()
                    selected -> Color.WHITE
                    else -> Ui.MUTED
                })
                setPadding(0, dp(4), 0, 0)
            })
            segmented.addView(card)
        }
        content.addView(segmented)
        content.addView(Ui.spacer(this, 12))

        // Platform protection rows with real icons
        val platforms = Ui.card(this)
        platforms.addView(Ui.title(this, "حماية المنصات"))
        listOf(
            "com.instagram.android" to "Instagram Reels",
            "com.google.android.youtube" to "YouTube Shorts",
            "com.facebook.katana" to "Facebook Reels",
            "com.zhiliaoapp.musically" to "TikTok"
        ).forEach { (pkg, label) ->
            val row = Ui.row(this)
            row.setPadding(0, dp(6), 0, dp(6))
            row.addView(PlatformIcon.view(this, pkg, 42))
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            texts.addView(TextView(this).apply {
                text = label; textSize = 15f; setTextColor(Ui.INK)
                typeface = Typeface.DEFAULT_BOLD
            })
            val guarded = pkg in store.guardedPackages && store.appGuardEnabled
            texts.addView(TextView(this).apply {
                text = when {
                    !isInstalled(pkg) -> "غير مثبت"
                    guarded -> "محظور بالكامل ✓"
                    accessibilityEnabled() && store.blockReels -> "الريلز محظور ✓"
                    else -> "فعّل الحماية لحظره"
                }
                textSize = 12f; setTextColor(Ui.MUTED)
            })
            val guardedNow = pkg in store.guardedPackages && store.appGuardEnabled
            texts.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = if (guardedNow) 100 else if (pkg in store.guardedPackages) 55 else 12
                progressTintList = android.content.res.ColorStateList.valueOf(
                    if (guardedNow) accent else Ui.MUTED)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Ui.LINE)
                layoutParams = LinearLayout.LayoutParams(-1, dp(5)).apply {
                    topMargin = dp(4); marginEnd = dp(10)
                }
            })
            row.addView(texts)
            row.addView(Switch(this).apply {
                isChecked = pkg in store.guardedPackages
                isEnabled = isInstalled(pkg) && !store.isStrictActive(now)
                setOnCheckedChangeListener { _, checked ->
                    store.guardedPackages =
                        if (checked) store.guardedPackages + pkg else store.guardedPackages - pkg
                    if (checked && !store.appGuardEnabled) {
                        section = SECTION_PROTECT
                        L10n.toast(this@MainActivity,
                            "فعّل حارس التطبيقات من هنا ليبدأ الحظر", Toast.LENGTH_LONG)
                    }
                    if (store.appGuardEnabled) {
                        try { AppGuardService.start(this@MainActivity) } catch (_: Exception) { }
                    }
                    render()
                }
            })
            platforms.addView(row)
        }
        platforms.addView(Ui.body(this,
            "درع إمكانية الوصول يحظر الدخول إلى الريلز والشورتس داخل التطبيقات، وحارس التطبيقات يحظر التطبيقات الخطرة التي تختارها بالكامل.",
            12f, Ui.MUTED))
        content.addView(platforms)

        val daily = Ui.card(this)
        val verse = Content.verseOfDay()
        val hadith = Content.hadithOfDay()
        daily.addView(Ui.title(this, "🌿 آية وحديث اليوم"))
        daily.addView(Ui.body(this, verse.text, 17f))
        daily.addView(Ui.body(this, verse.source, 13f, Ui.MUTED))
        daily.addView(Ui.body(this, hadith.text, 15f))
        daily.addView(Ui.body(this, hadith.source, 13f, Ui.MUTED))
        daily.addView(Ui.body(this, "💡 ${Content.motivationOfDay()}", 14f, accent))
        content.addView(daily)

        val summary = Ui.card(this)
        summary.addView(Ui.title(this, "🛡️ حمايتك الآن"))
        summary.addView(Ui.body(this, "🌐 حظر المواقع (Private DNS): ${privateDnsStatus()}", 14f))
        summary.addView(Ui.body(this,
            "📱 حارس التطبيقات: ${if (store.appGuardEnabled) "مفعّل (${store.guardedPackages.size} تطبيق محظور)" else "غير مفعّل"}", 14f))
        summary.addView(Ui.body(this,
            "🔐 مسؤول الجهاز: ${if (deviceAdminActive()) "مفعّل ✓" else "غير مفعّل"}  •  ⏳ الوضع الصارم: ${if (store.isStrictActive(now)) "مفعّل" else "غير مفعّل"}", 14f))
        val tasksDoneToday = listOf("quran", "adhkar_morning", "adhkar_evening", "hadith")
            .count { store.isTaskDone(it) }
        summary.addView(Ui.body(this, "✅ مهام اليوم: $tasksDoneToday من 4", 14f))
        if (!store.protectionActivated) {
            summary.addView(Ui.primaryButton(this, "🛡️ تفعيل الحماية تلقائيًا", accent) {
                startProtectionSetup()
            })
        }
        summary.addView(Ui.ghostButton(this, "فتح مركز الحماية") { section = SECTION_PROTECT; render() })
        content.addView(summary)

        val stats = Ui.card(this)
        stats.addView(Ui.title(this, "📊 آخر ٧ أيام"))
        store.taskHistory(7).forEach { (dayLabel, count) ->
            val row = Ui.row(this)
            row.addView(TextView(this).apply {
                text = dayLabel; textSize = 14f; setTextColor(Ui.MUTED)
                layoutParams = LinearLayout.LayoutParams(dp(56), -2)
            })
            row.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 4; progress = count
                progressTintList = android.content.res.ColorStateList.valueOf(accent)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            row.addView(TextView(this).apply {
                text = " $count/4"; textSize = 14f; setTextColor(Ui.INK)
            })
            stats.addView(row)
        }
        if (store.relapseHistoryMs.isNotEmpty()) {
            stats.addView(Ui.body(this,
                "مرات التعثر المسجلة: ${store.relapseHistoryMs.size} — كل قيام بعدها انتصار.", 13f, Ui.MUTED))
        }
        content.addView(stats)

        content.addView(Ui.primaryButton(this, "⚡ رغبة الآن — خطة طوارئ", 0xFFB3261E.toInt()) {
            section = SECTION_URGE
            render()
        })

        val certs = Ui.card(this)
        certs.addView(Ui.title(this, "🏆 الشهادات والكؤوس"))
        val earned = Counter.earnedMilestones(best)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var rowLayout: LinearLayout? = null
        Counter.MILESTONES.forEachIndexed { index, days ->
            if (index % 3 == 0) {
                rowLayout = Ui.row(this)
                grid.addView(rowLayout)
            }
            val got = days in earned
            rowLayout?.addView(TextView(this).apply {
                text = if (got) "🏆\n$days يوم" else "🔒\n$days يوم"
                gravity = Gravity.CENTER
                textSize = 14f
                setTextColor(if (got) Color.WHITE else Ui.MUTED)
                background = Ui.rounded(
                    if (got) 0xFFB8860B.toInt() else Ui.CARD, 14, this@MainActivity
                )
                setPadding(dp(6), dp(10), dp(6), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                }
            })
        }
        certs.addView(grid)
        certs.addView(Ui.body(this, "الشهادات لا تضيع أبدًا، حتى لو تعثرت يومًا.", 13f, Ui.MUTED))
        content.addView(certs)

        val why = Ui.card(this)
        why.addView(Ui.title(this, "لماذا بدأت؟"))
        if (store.whyIStarted.isNotBlank()) {
            why.addView(Ui.body(this, store.whyIStarted, 16f))
        }
        why.addView(Ui.ghostButton(this, if (store.whyIStarted.isBlank()) "اكتب سببك" else "تعديل") {
            promptText("لماذا بدأت؟", store.whyIStarted) { text ->
                store.whyIStarted = text
                render()
            }
        })
        content.addView(why)

        val relapse = Ui.card(this)
        relapse.addView(Ui.title(this, "تعثرت؟"))
        relapse.addView(Ui.body(
            this,
            "التعثر ليس نهاية الطريق. سيبدأ العداد الحالي من جديد، لكن مجموع أيامك النظيفة وشهاداتك ستبقى محفوظة.",
            14f, Ui.MUTED
        ))
        relapse.addView(Ui.ghostButton(this, "تسجيل تعثر وبدء من جديد") {
            AlertDialog.Builder(this)
                .setTitle(L10n.tr(this, "بدء من جديد؟"))
                .setMessage(L10n.tr(this, "سيتصفر العداد الحالي فقط. مجموع أيامك النظيفة وشهاداتك لن تضيع."))
                .setPositiveButton(L10n.tr(this, "نعم، أبدأ من جديد")) { _, _ ->
                    store.recordRelapseWithHistory(System.currentTimeMillis())
                    L10n.toast(this, "بداية جديدة. أنت أقوى مما تظن.", Toast.LENGTH_LONG)
                    render()
                }
                .setNegativeButton(L10n.tr(this, "إلغاء"), null)
                .show()
        })
        content.addView(relapse)
    }

    // ---------- Tasks ----------
    private fun renderTasks() {
        content.addView(Ui.title(this, "مهام اليوم", 18f))
        content.addView(Ui.body(this, "أنجزها واحدة واحدة، واضغط «هل أتممت؟» عند الانتهاء.", 14f, Ui.MUTED))

        val quranCard = Ui.card(this)
        val minutesRow = Ui.row(this)
        minutesRow.addView(Ui.chip(this, "قرآن ١٥ دقيقة", store.quranMinutes == 15, accent) {
            store.quranMinutes = 15; render()
        })
        minutesRow.addView(Ui.chip(this, "قرآن ٣٠ دقيقة", store.quranMinutes == 30, accent) {
            store.quranMinutes = 30; render()
        })
        quranCard.addView(minutesRow)
        quranCard.addView(taskRow("quran", "📖 قراءة القرآن ${store.quranMinutes} دقيقة"))
        content.addView(quranCard)

        val rest = Ui.card(this)
        rest.addView(taskRow("adhkar_morning", "🌅 أذكار الصباح"))
        rest.addView(taskRow("adhkar_evening", "🌇 أذكار المساء"))
        rest.addView(taskRow("hadith", "📜 حفظ حديث"))
        content.addView(rest)

        val hadithCard = Ui.card(this)
        val h = Content.hadithOfDay()
        hadithCard.addView(Ui.title(this, "📜 حديث اليوم للحفظ"))
        hadithCard.addView(Ui.body(this, h.text, 16f))
        hadithCard.addView(Ui.body(this, h.source + " — كرره بصوتك ٥ مرات ثم حاول تسميعه دون نظر.", 13f, Ui.MUTED))
        content.addView(hadithCard)

        content.addView(adhkarCard("🌅 أذكار الصباح", Content.MORNING_ADHKAR))
        content.addView(adhkarCard("🌇 أذكار المساء", Content.EVENING_ADHKAR))

        val doneCount = listOf("quran", "adhkar_morning", "adhkar_evening", "hadith")
            .count { store.isTaskDone(it) }
        content.addView(Ui.body(this, "أنجزت اليوم $doneCount من 4 مهام.", 15f, accent))
    }

    private fun taskRow(taskId: String, label: String): View {
        val row = Ui.row(this)
        val done = store.isTaskDone(taskId)
        row.addView(TextView(this).apply {
            text = label
            textSize = 16f
            setTextColor(if (done) Ui.MUTED else Ui.INK)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setPadding(0, dp(10), 0, dp(10))
        })
        row.addView(Button(this).apply {
            text = if (done) "✓ أتممت" else "هل أتممت؟"
            textSize = 14f
            setTextColor(if (done) Color.WHITE else Ui.INK)
            background = if (done) Ui.gradient(accent, 999, this@MainActivity) else Ui.rounded(Ui.CARD, 999, this@MainActivity, Ui.LINE)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener {
                store.setTaskDone(taskId, !done)
                render()
            }
        })
        return row
    }

    // ---------- Urge / emergency ----------
    private fun renderUrge() {
        content.addView(Ui.title(this, "⚡ رغبة الآن", 18f))
        content.addView(Ui.body(
            this,
            "الرغبة موجة، وستمر. أعطِ نفسك 10 دقائق فقط قبل أي قرار.",
            15f, Ui.MUTED
        ))
        if (store.whyIStarted.isNotBlank()) {
            val why = Ui.card(this)
            why.addView(Ui.title(this, "تذكّر لماذا بدأت"))
            why.addView(Ui.body(this, store.whyIStarted, 17f))
            content.addView(why)
        }
        val timerCard = Ui.card(this)
        urgeTimerView = TextView(this).apply {
            text = "10:00"
            textSize = 56f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Ui.INK)
        }
        timerCard.addView(urgeTimerView)
        timerCard.addView(Ui.primaryButton(this, "ابدأ مؤقت ١٠ دقائق", accent) {
            urgeEndMs = System.currentTimeMillis() + 10 * 60 * 1000L
            tickUrge()
        })
        content.addView(timerCard)

        val steps = Ui.card(this)
        steps.addView(Ui.title(this, "خطوات فورية"))
        listOf(
            "🫁 تنفّس ببطء: شهيق ٤ ثوانٍ، حبس ٤، زفير ٦. كرر ٥ مرات.",
            "💧 قم وتوضأ أو اغسل وجهك بماء بارد.",
            "🚶 اخرج وامشِ ٥ دقائق، أو غيّر الغرفة فورًا.",
            "📞 اتصل بصديق تثق به أو راسله.",
            "📖 اقرأ صفحة قرآن أو أكمل مهمة من مهام اليوم.",
            "⏳ ذكّر نفسك: هذه اللحظة عابرة، ولا شيء يستحق أن تدمر نفسك من أجله."
        ).forEach { steps.addView(Ui.body(this, it, 15f)) }
        steps.addView(Ui.ghostButton(this, "الذهاب لمهام اليوم") {
            section = SECTION_TASKS
            render()
        })
        content.addView(steps)
    }

    private fun tickUrge() {
        val remaining = urgeEndMs - System.currentTimeMillis()
        val view = urgeTimerView ?: return
        if (remaining <= 0) {
            view.text = "00:00"
            L10n.toast(this, "أحسنت. مرّت الموجة وأنت ثابت.", Toast.LENGTH_LONG)
            return
        }
        val totalSec = (remaining / 1000).toInt()
        view.text = String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60)
        handler.postDelayed({ tickUrge() }, 250)
    }

    // ---------- Protection ----------
    private fun renderProtection(only: String) {
        val now = System.currentTimeMillis()
        val strict = store.isStrictActive(now)
        subHeader(sectionTitle(section), if (section == "settings_permissions") SECTION_SETTINGS else SECTION_PROTECT)

        // Status / diagnostics
        val status = Ui.card(this)
        status.addView(Ui.title(this, "حالة الحماية"))
        status.addView(Ui.body(this, "🌐 حظر المواقع التلقائي: ${privateDnsStatus()}", 15f))
        status.addView(Ui.body(
            this,
            "🛡️ درع إمكانية الوصول: ${if (accessibilityEnabled()) "مفعّل ✓" else "غير مفعّل"}",
            15f
        ))
        status.addView(Ui.body(
            this,
            "🔐 مسؤول الجهاز: ${if (deviceAdminActive()) "مفعّل ✓" else "غير مفعّل"}",
            15f
        ))
        status.addView(Ui.body(
            this,
            if (strict) "⏳ الوضع الصارم: مفعّل حتى ${formatDateTime(store.strictUntilMs)}"
            else "⏳ الوضع الصارم: غير مفعّل",
            15f
        ))
        status.addView(Ui.body(this, "🚫 مرات الحظر حتى الآن: ${store.blockCount}", 15f))
        val hz = RefreshRate.info(this)
        status.addView(Ui.body(
            this,
            "🖥️ معدل تحديث الشاشة: الحالي ${hz.currentHz.toInt()}Hz • الأقصى ${hz.maxHz.toInt()}Hz" +
                if (hz.supportedHz.isNotEmpty())
                    " (المتاح: ${hz.supportedHz.joinToString("/") { it.toInt().toString() }}Hz)"
                else "",
            14f, Ui.MUTED
        ))
        if (only == "permissions") {
            content.addView(status)
            content.addView(activateCard())
        }
        if (only == "focus") content.addView(focusCard())
        if (only == "profiles") profilesCards().forEach { content.addView(it) }

        // Automatic website blocking
        val dns = Ui.card(this)
        dns.addView(Ui.title(this, "🌐 حظر المواقع تلقائيًا"))
        dns.addView(Ui.body(
            this,
            "حظر المواقع يعمل بفلترة DNS خاصة دون VPN، فلا تتأثر سرعة الإنترنت ولا تظهر أيقونة VPN. " +
                "لا تحتاج نسخ أو لصق أي شيء: اضغط «تفعيل الحماية» وسيضبط التطبيق كل شيء تلقائيًا " +
                "بعد موافقات النظام. الحالة الآن: ${privateDnsStatus()}",
            14f, Ui.MUTED
        ))
        if (store.dnsAutoStatus == "failed" && !ProtectionSetup.privateDnsConfigured(this)) {
            dns.addView(Ui.body(this,
                "تعذّر الإعداد التلقائي في المحاولة السابقة (قد تختلف شاشة الإعدادات حسب الهاتف). " +
                    "حاول مرة أخرى واترك شاشة الإعدادات مفتوحة حتى ينتهي الضبط.",
                13f, 0xFFB3261E.toInt()))
            dns.addView(Ui.primaryButton(this, "إعادة الإعداد التلقائي", accent) {
                startProtectionSetup()
            })
        }
        if (Build.VERSION.SDK_INT < 28) {
            dns.addView(Ui.body(this, "ملحوظة: فلترة DNS الخاصة متاحة من Android 9 فأحدث.", 13f, Ui.MUTED))
        }
        if (only == "keywords") content.addView(dns)

        // Accessibility shield
        val shield = Ui.card(this)
        shield.addView(Ui.title(this, "🛡️ درع الريلز والكلمات"))
        shield.addView(Ui.body(
            this,
            "درع إمكانية الوصول هو قلب الحماية: يحظر الدخول إلى Reels وShorts وتيك توك، " +
                "وأي كلمة إباحية تُكتب في شريط عنوان المتصفح أو خانة بحث داخل تطبيق تُحظر فورًا قبل ظهور النتائج، بينما الكتابة في المحادثات والتعليقات لا تُحظر أبدًا والبحث العادي يبقى متاحًا. " +
                "الفحص كله على الجهاز ولا يُرسل أي شيء لأي خادم.",
            14f, Ui.MUTED
        ))
        shield.addView(toggleRow("حظر الريلز والشورتس", store.blockReels, enabled = !strict) {
            store.blockReels = it; render()
        })
        shield.addView(toggleRow("حظر الكلمات والمواقع", store.blockKeywords, enabled = !strict) {
            store.blockKeywords = it; render()
        })
        if (!accessibilityEnabled()) {
            shield.addView(Ui.primaryButton(this, "تفعيل الحماية تلقائيًا", accent) {
                startProtectionSetup()
            })
        }
        if (only == "reels" || only == "keywords") content.addView(shield)

        // App Guard (Usage Access + overlay)
        run {
            val guard = Ui.card(this)
            guard.addView(Ui.title(this, "📱 حارس التطبيقات"))
            guard.addView(Ui.body(this,
                "اختر التطبيقات الخطرة عليك، وسيعرض الحارس شاشة الحظر فور فتحها. " +
                    "يحتاج إذنين تمنحهما أنت من إعدادات النظام: الوصول لبيانات الاستخدام " +
                    "(لمعرفة التطبيق المفتوح) والظهور فوق التطبيقات (لعرض شاشة الحظر). " +
                    "كل الفحص على جهازك ولا يُرسل أي شيء لأي خادم.",
                14f, Ui.MUTED))
            guard.addView(Ui.body(this,
                "إذن الاستخدام: ${if (usageAccessGranted()) "ممنوح ✓" else "غير ممنوح"}  •  " +
                    "إذن الظهور فوق التطبيقات: ${if (overlayGranted()) "ممنوح ✓" else "غير ممنوح"}",
                14f))
            guard.addView(Ui.ghostButton(this, "منح إذن الوصول لبيانات الاستخدام") {
                try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                catch (_: Exception) { L10n.toast(this, "افتح الإعدادات ← الوصول الخاص ← الوصول لبيانات الاستخدام", Toast.LENGTH_LONG) }
            })
            guard.addView(Ui.ghostButton(this, "منح إذن الظهور فوق التطبيقات") {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) } catch (_: Exception) { }
                }
            })
            Content.RISKY_APPS.forEach { (pkg, label) ->
                val installed = isInstalled(pkg)
                val appRow = Ui.row(this)
                appRow.setPadding(0, dp(4), 0, dp(4))
                appRow.addView(PlatformIcon.view(this, pkg, 40))
                val toggle = toggleRow(
                    if (installed) "حظر $label" else "$label (غير مثبت)",
                    pkg in store.guardedPackages,
                    enabled = installed && !strict
                ) { checked ->
                    store.guardedPackages =
                        if (checked) store.guardedPackages + pkg else store.guardedPackages - pkg
                    if (store.appGuardEnabled) {
                        try { AppGuardService.start(this) } catch (_: Exception) { }
                    }
                    render()
                }
                toggle.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                appRow.addView(toggle)
                guard.addView(appRow)
            }
            guard.addView(toggleRow("تفعيل حارس التطبيقات", store.appGuardEnabled, enabled = !strict) { on ->
                if (on && (!usageAccessGranted() || !overlayGranted())) {
                    L10n.toast(this, "امنح الإذنين أولًا من الزرين بالأعلى", Toast.LENGTH_LONG)
                    render()
                    return@toggleRow
                }
                store.appGuardEnabled = on
                if (Build.VERSION.SDK_INT >= 33 && on) {
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
                }
                try {
                    if (on) AppGuardService.start(this) else AppGuardService.stop(this)
                } catch (_: Exception) { }
                render()
            })
            if (only == "apps") content.addView(guard)
        }

        // Night / sleep protection clock arc
        val night = Ui.card(this)
        night.gravity = Gravity.CENTER_HORIZONTAL
        night.addView(Ui.title(this, "🌙 حماية الليل"))
        night.addView(Ui.body(this,
            "في ساعات الخطر الليلية تُحظر كل التطبيقات الخطرة تلقائيًا. الأساسيات كالمكالمات والمنبه لا تتأثر.",
            13f, Ui.MUTED))
        night.addView(NightArcView(this).apply {
            startHour = store.nightStartHour
            endHour = store.nightEndHour
            accent = this@MainActivity.accent
            mutedColor = Ui.MUTED; trackColor = Ui.LINE; inkColor = Ui.INK
            layoutParams = LinearLayout.LayoutParams(dp(240), dp(160)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        })
        val nightRow = Ui.row(this)
        nightRow.addView(Ui.chip(this,
            "البداية ${String.format("%02d:00", store.nightStartHour)}", false, accent) {
            TimePickerDialog(this, { _, hour, _ ->
                store.nightStartHour = hour; render()
            }, store.nightStartHour, 0, true).show()
        })
        nightRow.addView(Ui.chip(this,
            "النهاية ${String.format("%02d:00", store.nightEndHour)}", false, accent) {
            TimePickerDialog(this, { _, hour, _ ->
                store.nightEndHour = hour; render()
            }, store.nightEndHour, 0, true).show()
        })
        night.addView(nightRow)
        night.addView(toggleRow("تفعيل حماية الليل", store.nightGuardEnabled, enabled = !strict) { on ->
            if (on && (!usageAccessGranted() || !overlayGranted())) {
                L10n.toast(this, "حماية الليل تحتاج إذني حارس التطبيقات أولًا", Toast.LENGTH_LONG)
                render()
                return@toggleRow
            }
            store.nightGuardEnabled = on
            try {
                if (on) AppGuardService.start(this)
                else if (!store.appGuardEnabled) AppGuardService.stop(this)
            } catch (_: Exception) { }
            render()
        })
        if (store.isNightWindowActive()) {
            night.addView(Ui.body(this, "حماية الليل نشطة الآن 🌙", 14f, accent))
        }
        if (only == "night") content.addView(night)

        // Blind personal blocklist
        val blind = Ui.card(this)
        blind.addView(Ui.title(this, "🔒 قائمتك الشخصية (مخفية)"))
        blind.addView(Ui.body(
            this,
            "القائمة لا تُعرض أبدًا، حتى بالرمز أو البصمة. أضف كلمة أو موقعًا دون رؤية أي عناصر موجودة. " +
                "عدد عناصرك الشخصية: ${store.personalCount}",
            14f, Ui.MUTED
        ))
        blind.addView(Ui.primaryButton(this, "إضافة كلمة / موقع", accent) {
            promptText("إضافة للحظر", "") { item ->
                if (item.isBlank()) return@promptText
                val added = store.addPersonalItem(item)
                L10n.toast(
                    this,
                    if (added) "تمت الإضافة إلى الحظر" else "موجودة أصلًا أو غير صالحة",
                    Toast.LENGTH_SHORT
                )
                render()
            }
        })
        blind.addView(Ui.ghostButton(this, "اختبار: هل هذا محظور؟") {
            promptText("اكتب كلمة أو موقعًا للاختبار", "") { item ->
                if (item.isBlank()) return@promptText
                val blocked = Blocklist.isBlocked(item, store.personalHashes)
                L10n.toast(
                    this,
                    if (blocked) "🚫 محظور" else "غير محظور",
                    Toast.LENGTH_LONG
                )
            }
        })
        blind.addView(Ui.ghostButton(this, "حذف عنصر (بإعادة كتابته)") {
            if (strict) {
                L10n.toast(this, "لا يمكن التخفيف أثناء الوضع الصارم", Toast.LENGTH_LONG)
                return@ghostButton
            }
            promptText("أعد كتابة العنصر لحذفه", "") { item ->
                val removed = store.removePersonalItem(item)
                L10n.toast(
                    this,
                    if (removed) "تم الحذف" else "هذا العنصر ليس في قائمتك الشخصية",
                    Toast.LENGTH_SHORT
                )
                render()
            }
        })
        if (only == "keywords") content.addView(blind)

        // Strict mode + device admin
        val strictCard = Ui.card(this)
        strictCard.addView(Ui.title(this, "⏳ الوضع الصارم"))
        strictCard.addView(Ui.body(
            this,
            "عند تفعيله لا يمكن إيقاف الحماية أو تخفيفها أو تغيير التمويه حتى انتهاء المدة. " +
                "تنبيه صادق: في هذه النسخة الحماية بأفضل جهد ممكن؛ المنع الكامل للحذف والوضع الآمن " +
                "يحتاج مرحلة Device Owner لاحقًا. تثبيت وحذف التطبيقات الأخرى يبقى طبيعيًا دائمًا.",
            14f, Ui.MUTED
        ))
        if (strict) {
            strictCard.addView(Ui.body(this, "مفعّل حتى ${formatDateTime(store.strictUntilMs)}", 16f, accent))
            strictCard.addView(Ui.body(this,
                "طريقة الفتح: ${StrictUnlock.label(store.strictUnlockMethod)}", 13f, Ui.MUTED))
            strictCard.addView(Ui.ghostButton(this, "تمديد يومًا إضافيًا") {
                store.strictUntilMs = store.strictUntilMs + Counter.DAY_MS
                render()
            })
            if (store.strictUnlockMethod != "timer") {
                strictCard.addView(Ui.ghostButton(this, "🔓 فتح مبكر بطريقة الفتح المختارة") {
                    earlyUnlock()
                })
            }
        } else {
            strictCard.addView(Ui.body(this, "طريقة فتح الوضع الصارم قبل انتهائه:", 13f, Ui.MUTED))
            var methodRow: LinearLayout? = null
            StrictUnlock.METHODS.forEachIndexed { index, (method, label) ->
                if (index % 2 == 0) {
                    methodRow = Ui.row(this)
                    strictCard.addView(methodRow)
                }
                methodRow?.addView(Ui.chip(this, label,
                    store.strictUnlockMethod == method, accent) {
                    if (method == "pin" && !store.pinEnabled) {
                        L10n.toast(this,
                            "عيّن رقمًا سريًا أولًا من الإعدادات", Toast.LENGTH_LONG)
                    } else {
                        store.strictUnlockMethod = method
                        render()
                    }
                })
            }
            val durations = listOf(
                "ساعة" to 60 * 60 * 1000L,
                "يوم" to Counter.DAY_MS,
                "٧ أيام" to 7 * Counter.DAY_MS,
                "٣٠ يومًا" to 30 * Counter.DAY_MS
            )
            val row = Ui.row(this)
            durations.forEach { (label, ms) ->
                row.addView(Ui.chip(this, label, false, accent) {
                    AlertDialog.Builder(this)
                        .setTitle(L10n.tr(this, "تفعيل الوضع الصارم ($label)؟"))
                        .setMessage(L10n.tr(this, "لن تستطيع إيقاف الحماية أو تخفيفها حتى انتهاء المدة."))
                        .setPositiveButton(L10n.tr(this, "تفعيل")) { _, _ ->
                            activateStrict(ms)
                        }
                        .setNegativeButton(L10n.tr(this, "إلغاء"), null)
                        .show()
                })
            }
            strictCard.addView(row)
        }
        if (!deviceAdminActive()) {
            strictCard.addView(Ui.ghostButton(this, "تفعيل مسؤول الجهاز (حماية إضافية)") {
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(
                        DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                        ComponentName(this@MainActivity, AdminReceiver::class.java)
                    )
                    putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        L10n.tr(this@MainActivity, "يساعد في حماية التطبيق من الإيقاف السريع.")
                    )
                }
                startActivity(intent)
            })
        }
        if (only == "strict") content.addView(strictCard)
    }


    // ---------- Focus session / take a break ----------
    private fun focusCard(): View {
        val now = System.currentTimeMillis()
        val eff = Profiles.effective(store, now)
        val card = Ui.card(this)
        card.addView(Ui.title(this, "🎯 جلسة تركيز"))
        card.addView(Ui.body(this,
            "جلسة بومودورو: تُحظر التطبيقات الخطرة والريلز والكلمات أثناءها، " +
                "ويمكن كتم الإشعارات. «استراحة قصيرة» تخفف جلسة التركيز فقط، " +
                "ولا تمس الحماية الأساسية أبدًا.",
            13f, Ui.MUTED))
        when {
            eff.onBreak -> {
                val leftMin = ((store.breakUntilMs - now) / 60000L).coerceAtLeast(1)
                card.addView(Ui.body(this, "☕ استراحة قصيرة — تبقى $leftMin دقيقة", 15f, accent))
                card.addView(Ui.primaryButton(this, "العودة للتركيز الآن", accent) {
                    store.breakUntilMs = 0L
                    NotificationSilence.sync(this, store)
                    render()
                })
            }
            eff.focusSessionActive -> {
                val leftMin = ((store.focusUntilMs - now) / 60000L).coerceAtLeast(1)
                card.addView(Ui.body(this, "🎯 التركيز يعمل — تبقى $leftMin دقيقة", 15f, accent))
                val row = Ui.row(this)
                row.addView(Ui.chip(this, "☕ استراحة ٥ دقائق", false, accent) {
                    store.breakUntilMs = System.currentTimeMillis() + 5 * 60_000L
                    store.focusUntilMs += 5 * 60_000L
                    NotificationSilence.sync(this, store)
                    render()
                })
                if (!store.isStrictActive(now)) {
                    row.addView(Ui.chip(this, "إنهاء الجلسة", false, accent) {
                        store.focusUntilMs = 0L; store.breakUntilMs = 0L
                        NotificationSilence.sync(this, store)
                        render()
                    })
                }
                card.addView(row)
            }
            else -> {
                val row = Ui.row(this)
                listOf(25, 50, 90).forEach { minutes ->
                    row.addView(Ui.chip(this, "$minutes دقيقة", false, accent) {
                        store.focusUntilMs =
                            System.currentTimeMillis() + minutes * 60_000L
                        store.breakUntilMs = 0L
                        try { AppGuardService.start(this) } catch (_: Exception) { }
                        NotificationSilence.sync(this, store)
                        L10n.toast(this, "بدأت جلسة التركيز 🎯", Toast.LENGTH_SHORT)
                        render()
                    })
                }
                card.addView(row)
            }
        }
        if (!NotificationSilence.policyAccessGranted(this)) {
            card.addView(Ui.ghostButton(this, "السماح بكتم الإشعارات (عدم الإزعاج)") {
                try {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                } catch (_: Exception) {
                    L10n.toast(this,
                        "الإعدادات ← الصوت ← عدم الإزعاج ← الوصول للتطبيقات",
                        Toast.LENGTH_LONG)
                }
            })
        }
        return card
    }

    // ---------- Protection profiles ----------
    private fun profilesCards(): List<View> {
        val strict = store.isStrictActive(System.currentTimeMillis())
        val eff = Profiles.effective(store)
        val cards = mutableListOf<View>()
        val head = Ui.card(this)
        head.addView(Ui.title(this, "🗂️ ملفات الحماية"))
        head.addView(Ui.body(this,
            "لكل ملف جدوله وحده اليومي ومفاتيحه. الملفات النشطة الآن: " +
                eff.activeProfiles.joinToString("، ") { Profiles.label(it) } +
                if (eff.dailyLimitMinutes > 0)
                    " • الحد اليومي للتطبيقات الخطرة: ${eff.dailyLimitMinutes} دقيقة" else "",
            13f, Ui.MUTED))
        cards.add(head)
        Profiles.ALL.forEach { profile ->
            val card = Ui.card(this)
            card.addView(Ui.title(this, Profiles.label(profile) +
                if (profile in eff.activeProfiles) " • نشط الآن" else ""))
            card.addView(Ui.body(this, Profiles.description(profile), 13f, Ui.MUTED))
            card.addView(toggleRow("تفعيل الملف", store.profileEnabled(profile),
                enabled = !strict || profile == Profiles.ALWAYS) {
                store.setProfileEnabled(profile, it); render()
            })
            if (profile != Profiles.ALWAYS) {
                card.addView(toggleRow("جدول يومي", store.profileScheduleEnabled(profile),
                    enabled = !strict) {
                    store.setProfileScheduleEnabled(profile, it); render()
                })
                val schedRow = Ui.row(this)
                schedRow.addView(Ui.chip(this,
                    "من ${String.format("%02d:00", store.profileStartHour(profile))}",
                    false, accent) {
                    if (!strict) TimePickerDialog(this, { _, hour, _ ->
                        store.setProfileStartHour(profile, hour); render()
                    }, store.profileStartHour(profile), 0, true).show()
                })
                schedRow.addView(Ui.chip(this,
                    "إلى ${String.format("%02d:00", store.profileEndHour(profile))}",
                    false, accent) {
                    if (!strict) TimePickerDialog(this, { _, hour, _ ->
                        store.setProfileEndHour(profile, hour); render()
                    }, store.profileEndHour(profile), 0, true).show()
                })
                card.addView(schedRow)
            }
            val toggles = listOf(
                Store.PROFILE_APPS to "حظر التطبيقات الخطرة",
                Store.PROFILE_WEBSITES to "حظر المواقع",
                Store.PROFILE_KEYWORDS to "حظر الكلمات",
                Store.PROFILE_REELS to "حظر الريلز والشورتس",
                Store.PROFILE_SILENCE to "كتم الإشعارات"
            )
            toggles.forEach { (field, label) ->
                card.addView(toggleRow(label, store.profileToggle(profile, field),
                    enabled = !strict) {
                    store.setProfileToggle(profile, field, it)
                    NotificationSilence.sync(this, store)
                    render()
                })
            }
            card.addView(Ui.body(this, "الحد اليومي للتطبيقات الخطرة:", 13f, Ui.MUTED))
            val limitRow = Ui.row(this)
            listOf(0 to "بلا حد", 30 to "٣٠ د", 60 to "ساعة", 120 to "ساعتان")
                .forEach { (minutes, label) ->
                    limitRow.addView(Ui.chip(this, label,
                        store.profileDailyLimit(profile) == minutes, accent) {
                        if (!strict) {
                            store.setProfileDailyLimit(profile, minutes); render()
                        }
                    })
                }
            card.addView(limitRow)
            cards.add(card)
        }
        return cards
    }

    // ---------- Usage insights ----------
    private fun usageInsightsCard(): View {
        val card = Ui.card(this)
        card.addView(Ui.title(this, "📈 استخدامك اليوم"))
        if (!usageAccessGranted()) {
            card.addView(Ui.body(this,
                "امنح إذن الوصول لبيانات الاستخدام لترى وقت الشاشة وعدد مرات فتح التطبيقات. " +
                    "البيانات تبقى على جهازك فقط.", 13f, Ui.MUTED))
            card.addView(Ui.ghostButton(this, "منح إذن بيانات الاستخدام") {
                try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                catch (_: Exception) { }
            })
            return card
        }
        val today = UsageInsights.today(this)
        if (!today.hasData) {
            card.addView(Ui.body(this, "لا بيانات استخدام بعد اليوم.", 13f, Ui.MUTED))
            return card
        }
        card.addView(Ui.body(this,
            "⏱️ وقت الشاشة: ${UsageInsights.formatDuration(today.totalForegroundMs)}" +
                "  •  📱 مرات الفتح: ${today.totalOpens}", 14f))
        card.addView(Ui.body(this,
            "⚠️ التطبيقات الخطرة: ${UsageInsights.formatDuration(today.riskyForegroundMs)}",
            14f, accent))
        today.topRisky.forEach { app ->
            val row = Ui.row(this)
            row.addView(PlatformIcon.view(this, app.packageName, 36))
            row.addView(TextView(this).apply {
                text = "${app.label} — ${UsageInsights.formatDuration(app.foregroundMs)}" +
                    " • فُتح ${app.opens} مرة"
                textSize = 13.5f
                setTextColor(Ui.INK)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setPadding(0, dp(8), 0, dp(8))
            })
            card.addView(row)
        }
        return card
    }

    // ---------- Strict unlock ----------
    private fun activateStrict(durationMs: Long) {
        val method = store.strictUnlockMethod
        store.strictUnlockSeed = StrictUnlock.newSeed()
        when (method) {
            "friend", "qr" -> {
                val code = StrictUnlock.newFriendCode()
                store.strictUnlockHash = StrictUnlock.hash(code)
                store.strictUntilMs = System.currentTimeMillis() + durationMs
                val layout = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(20), dp(12), dp(20), dp(12))
                }
                if (method == "qr") {
                    layout.addView(QrCardView(this, code).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(190), dp(190)).apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                        }
                    })
                }
                layout.addView(Ui.body(this,
                    "كود الفتح: $code\nأعطه لشخص تثق به الآن؛ لن يظهر مرة أخرى. " +
                        "هو وحده يستطيع فتح الوضع الصارم قبل انتهائه.", 15f))
                AlertDialog.Builder(this)
                    .setTitle(L10n.tr(this, "كود صديقك المسؤول"))
                    .setView(layout)
                    .setPositiveButton(L10n.tr(this, "حفظته عند صديقي")) { _, _ -> render() }
                    .setCancelable(false)
                    .show()
            }
            else -> {
                store.strictUnlockHash = ""
                store.strictUntilMs = System.currentTimeMillis() + durationMs
                render()
            }
        }
    }

    private fun earlyUnlock() {
        when (store.strictUnlockMethod) {
            "pin" -> promptPin("أدخل الرقم السري لفتح الوضع الصارم") { pin ->
                if (store.verifyPin(pin)) finishEarlyUnlock()
                else L10n.toast(this, "رقم غير صحيح", Toast.LENGTH_SHORT)
            }
            "longtext" -> {
                val phrase = StrictUnlock.longPhrase(store.strictUnlockSeed)
                promptText("اكتب النص التالي حرفيًا:\n$phrase", "") { typed ->
                    if (typed.trim() == phrase) finishEarlyUnlock()
                    else L10n.toast(this, "النص غير مطابق — حاول مجددًا",
                        Toast.LENGTH_LONG)
                }
            }
            "friend", "qr" -> promptText(
                "أدخل كود الصديق المسؤول (المسح بالكاميرا قادم لاحقًا)", ""
            ) { code ->
                if (StrictUnlock.verify(store, code)) finishEarlyUnlock()
                else L10n.toast(this, "الكود غير صحيح", Toast.LENGTH_SHORT)
            }
            else -> L10n.toast(this,
                "طريقة الفتح هي المؤقت فقط — انتظر انتهاء المدة",
                Toast.LENGTH_LONG)
        }
    }

    private fun finishEarlyUnlock() {
        store.strictUntilMs = 0L
        store.strictUnlockHash = ""
        L10n.toast(this, "تم فتح الوضع الصارم", Toast.LENGTH_SHORT)
        render()
    }

    private fun toggleRow(
        label: String,
        checked: Boolean,
        enabled: Boolean,
        onChange: (Boolean) -> Unit
    ): View {
        val row = Ui.row(this)
        row.addView(TextView(this).apply {
            text = label
            textSize = 16f
            setTextColor(Ui.INK)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setPadding(0, dp(8), 0, dp(8))
        })
        row.addView(Switch(this).apply {
            isChecked = checked
            isEnabled = enabled
            setOnCheckedChangeListener { _, value -> onChange(value) }
        })
        return row
    }

    // ---------- Settings ----------
    private fun renderSettings(only: String) {
        val strict = store.isStrictActive(System.currentTimeMillis())
        subHeader(sectionTitle(section), SECTION_SETTINGS)
        if (only == "language") { content.addView(languageCard()); return }

        val themeCard = Ui.card(this)
        themeCard.addView(Ui.title(this, "🎨 المظهر"))
        themeCard.addView(Ui.body(this, "اختر الأسود أو الأبيض أو حسب نظام الهاتف، ولونك المفضل بالأسفل.", 14f, Ui.MUTED))
        val themeRow = Ui.row(this)
        listOf(
            Ui.THEME_DARK to "🌙 أسود",
            Ui.THEME_LIGHT to "☀️ أبيض",
            Ui.THEME_SYSTEM to "📱 النظام"
        ).forEach { (mode, label) ->
            themeRow.addView(Ui.chip(this, label, store.themeMode == mode, accent) {
                store.themeMode = mode
                render()
            })
        }
        themeCard.addView(themeRow)
        themeCard.addView(Ui.body(this,
            "أسلوب المظهر (الافتراضي: أسود):", 13f, Ui.MUTED))
        var styleRow: LinearLayout? = null
        AppearanceStyle.ALL.forEachIndexed { index, style ->
            if (index % 3 == 0) {
                styleRow = Ui.row(this)
                themeCard.addView(styleRow)
            }
            val selected = store.appearanceStyle == style.key
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = Ui.rounded(Ui.CARD, 16, this@MainActivity,
                    if (selected) accent else Ui.LINE)
                setPadding(dp(6), dp(6), dp(6), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                }
                isClickable = true
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    store.appearanceStyle = style.key
                    store.accentColor = style.accent
                    store.themeMode = if (style.dark) Ui.THEME_DARK else Ui.THEME_LIGHT
                    L10n.toast(this@MainActivity,
                        "تم تطبيق أسلوب: ${style.labelAr}", Toast.LENGTH_SHORT)
                    render()
                }
            }
            cell.addView(StylePreviewView(this, style).apply {
                layoutParams = LinearLayout.LayoutParams(dp(76), dp(98)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            })
            cell.addView(TextView(this).apply {
                text = (if (selected) "✓ " else "") + style.labelAr
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(if (selected) accent else Ui.MUTED)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setPadding(0, dp(4), 0, 0)
            })
            styleRow?.addView(cell)
        }
        if (only == "appearance") content.addView(themeCard)

        val blockCard = Ui.card(this)
        blockCard.addView(Ui.title(this, "🖼️ صورة شاشة الحظر"))
        blockCard.addView(Ui.body(this,
            "اختر الصورة التي تظهر عند الحظر مع رسالة التشجيع. الافتراضية: الأقواس الزمردية.",
            14f, Ui.MUTED))
        val previewRow = Ui.row(this)
        listOf(
            "emerald" to R.drawable.block_emerald,
            "dawn" to R.drawable.block_dawn,
            "night" to R.drawable.block_night,
            "white_gold" to R.drawable.block_white_gold
        ).forEach { (key, res) ->
            val selected = store.blockImage == key
            previewRow.addView(ImageView(this).apply {
                setImageResource(res)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = Ui.rounded(Color.TRANSPARENT, 16, this@MainActivity,
                    if (selected) accent else Ui.LINE)
                setPadding(dp(3), dp(3), dp(3), dp(3))
                layoutParams = LinearLayout.LayoutParams(0, dp(128), 1f).apply {
                    marginEnd = dp(8)
                }
                isClickable = true
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    store.blockImage = key
                    L10n.toast(this@MainActivity, "تم اختيار صورة شاشة الحظر", Toast.LENGTH_SHORT)
                    render()
                }
            })
        }
        blockCard.addView(previewRow)
        blockCard.addView(Ui.body(this,
            when (store.blockImage) {
                "dawn" -> "الحالية: نهر الفجر"
                "night" -> "الحالية: هلال الليل"
                "white_gold" -> "الحالية: أبيض وذهبي"
                "custom" -> "الحالية: صورتك الخاصة"
                else -> "الحالية: الأقواس الزمردية"
            }, 14f, accent))
        blockCard.addView(Ui.ghostButton(this, "اختيار صورة من المعرض") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }
            try { startActivityForResult(intent, REQUEST_CUSTOM_IMAGE) }
            catch (_: Exception) {
                L10n.toast(this, "لا يوجد تطبيق لاختيار الصور", Toast.LENGTH_LONG)
            }
        })
        blockCard.addView(Ui.ghostButton(this, "معاينة شاشة الحظر") {
            startActivity(Intent(this, BlockActivity::class.java))
        })
        if (only == "block") content.addView(blockCard)

        val disguiseCard = Ui.card(this)
        disguiseCard.addView(Ui.title(this, "🎭 الاسم والأيقونة (التمويه اختياري)"))
        disguiseCard.addView(Ui.body(
            this,
            "الافتراضي هو Find Your Self بدون تمويه. يمكنك اختياريًا تغيير الاسم والأيقونة الظاهرين على الشاشة الرئيسية. الحالي: ${DisguiseManager.labelFor(store.disguise)}",
            14f, Ui.MUTED
        ))
        val disguiseRow = Ui.row(this)
        DisguiseManager.ALL.forEach { name ->
            disguiseRow.addView(Ui.chip(this, DisguiseManager.labelFor(name), store.disguise == name, accent) {
                if (strict) {
                    L10n.toast(this, "لا يمكن التغيير أثناء الوضع الصارم", Toast.LENGTH_LONG)
                    return@chip
                }
                DisguiseManager.switchTo(this, name)
                store.disguise = name
                L10n.toast(this, "تم التغيير إلى ${DisguiseManager.labelFor(name)}", Toast.LENGTH_LONG)
                render()
            })
        }
        disguiseCard.addView(disguiseRow)
        disguiseCard.addView(Ui.body(
            this,
            "قد يتأخر ظهور الأيقونة الجديدة ثوانٍ حسب اللانشر. الإشعارات تبقى محايدة دائمًا.",
            13f, Ui.MUTED
        ))
        if (only == "lock") content.addView(disguiseCard)

        val colorCard = Ui.card(this)
        colorCard.addView(Ui.title(this, "🎨 لون التطبيق"))
        val colors = listOf(
            "أخضر" to 0xFF0E7C6B.toInt(),
            "ذهبي" to 0xFFB8860B.toInt(),
            "أزرق" to 0xFF2E6DA4.toInt(),
            "بنفسجي" to 0xFF6C4AB0.toInt(),
            "أسود" to 0xFF111111.toInt()
        )
        val colorRow = Ui.row(this)
        colors.forEach { (label, color) ->
            colorRow.addView(Ui.chip(this, label, accent == color, color) {
                store.accentColor = color
                render()
            })
        }
        colorCard.addView(colorRow)
        if (only == "appearance") content.addView(colorCard)

        val pinCard = Ui.card(this)
        pinCard.addView(Ui.title(this, "🔒 قفل التطبيق (اختياري)"))
        pinCard.addView(Ui.body(
            this,
            if (store.pinEnabled) "القفل بالرمز مفعّل." else "القفل غير مفعّل.",
            14f, Ui.MUTED
        ))
        pinCard.addView(Ui.ghostButton(this, if (store.pinEnabled) "تغيير الرمز" else "تعيين رمز") {
            promptPin("رمز جديد (٤ أرقام على الأقل)") { pin ->
                if (pin.length < 4) {
                    L10n.toast(this, "الرمز قصير جدًا", Toast.LENGTH_SHORT)
                } else {
                    store.setPin(pin)
                    L10n.toast(this, "تم تعيين الرمز", Toast.LENGTH_SHORT)
                    render()
                }
            }
        })
        if (store.pinEnabled) {
            pinCard.addView(Ui.ghostButton(this, "إلغاء القفل") {
                if (strict) {
                    L10n.toast(this, "لا يمكن الإلغاء أثناء الوضع الصارم", Toast.LENGTH_LONG)
                    return@ghostButton
                }
                promptPin("أدخل الرمز الحالي") { pin ->
                    if (store.verifyPin(pin)) {
                        store.clearPin()
                        L10n.toast(this, "تم إلغاء القفل", Toast.LENGTH_SHORT)
                        render()
                    } else {
                        L10n.toast(this, "رمز غير صحيح", Toast.LENGTH_SHORT)
                    }
                }
            })
        }
        if (only == "lock") content.addView(pinCard)

        val help = Ui.card(this)
        help.addView(Ui.title(this, "❓ المساعدة والخصوصية"))
        help.addView(Ui.body(this,
            "كيف تحميك؟ ١) درع إمكانية الوصول يحظر الريلز والشورتس والكلمات المحظورة داخل التطبيقات. " +
                "٢) حظر المواقع التلقائي بفلترة DNS خاصة دون VPN. ٣) حارس التطبيقات يحظر التطبيقات الخطرة التي تختارها. " +
                "٤) مسؤول الجهاز والوضع الصارم يصعّبان الإيقاف والحذف. ٥) قائمتك الشخصية مخفية وتُحفظ كبصمات فقط.\n\n" +
                "الخصوصية: لا حساب، لا خادم، لا تتبع، ولا صلاحية إنترنت أصلًا. كل بياناتك على هاتفك فقط.",
            14f, Ui.MUTED))
        help.addView(Ui.ghostButton(this, "إعادة معالج الإعداد") {
            section = SECTION_ONBOARD; render()
        })
        if (only == "help") content.addView(help)

        val about = Ui.card(this)
        about.addView(Ui.title(this, "عن التطبيق"))
        about.addView(Ui.body(
            this,
            "Find Your Self — نسخة 0.1.6. يدعم العربية والإنجليزية والإسبانية حسب لغة الهاتف، " +
                "ويعمل على Android 8 فأحدث، ويتكيف تلقائيًا مع معدل تحديث الشاشة حتى 120Hz فأعلى. " +
                "كل البيانات والفحص على الجهاز؛ لا يوجد خادم ولا تتبع.",
            14f, Ui.MUTED
        ))
        if (only == "about") content.addView(about)
    }

    // ---------- Progress / certificates ----------
    private fun renderProgress() {
        val now = System.currentTimeMillis()
        val streak = Counter.streakDays(store.streakStartMs, now)
        val best = maxOf(store.bestStreakDays, streak)
        content.addView(Ui.title(this, "تقدمي", 18f))
        val hero = Ui.card(this)
        hero.gravity = Gravity.CENTER_HORIZONTAL
        hero.addView(RingClockView(this).apply {
            startMs = store.streakStartMs
            accent = this@MainActivity.accent
            nextMilestoneDays = Counter.nextMilestone(streak) ?: 90
            inkColor = Ui.INK; mutedColor = Ui.MUTED; trackColor = Ui.LINE
            layoutParams = LinearLayout.LayoutParams(dp(260), dp(260)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        })
        hero.addView(Ui.body(this,
            "مجموع الأيام النظيفة: ${store.totalCleanDays + streak}  •  أفضل سلسلة: $best  •  مرات الحظر: ${store.blockCount}",
            14f, Ui.MUTED))
        content.addView(hero)

        val certs = Ui.card(this)
        certs.addView(Ui.title(this, "🏆 الشهادات والكؤوس"))
        val earned = Counter.earnedMilestones(best)
        var rowLayout: LinearLayout? = null
        Counter.MILESTONES.forEachIndexed { index, days ->
            if (index % 3 == 0) {
                rowLayout = Ui.row(this)
                certs.addView(rowLayout)
            }
            val got = days in earned
            rowLayout?.addView(TextView(this).apply {
                text = if (got) "🏆\n$days يوم\nشهادة إنجاز" else "🔒\n$days يوم"
                gravity = Gravity.CENTER
                textSize = 14f
                setTextColor(if (got) Ui.INK else Ui.MUTED)
                background = if (got) Ui.gradient(0xFFB8860B.toInt(), 16, this@MainActivity)
                    else Ui.rounded(Ui.CARD, 16, this@MainActivity, Ui.LINE)
                if (got) setTextColor(Color.WHITE)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                }
            })
        }
        certs.addView(Ui.body(this, "الشهادات لا تضيع أبدًا، حتى لو تعثرت يومًا.", 13f, Ui.MUTED))
        content.addView(certs)

        val stats = Ui.card(this)
        stats.addView(Ui.title(this, "📊 نشاط آخر ٧ أيام"))
        stats.addView(WeekChartView(this).apply {
            values = store.taskHistory(7)
            maxValue = 4
            accent = this@MainActivity.accent
            mutedColor = Ui.MUTED
            trackColor = Ui.LINE
            layoutParams = LinearLayout.LayoutParams(-1, dp(150))
        })
        store.taskHistory(7).forEach { (dayLabel, count) ->
            val row = Ui.row(this)
            row.addView(TextView(this).apply {
                text = dayLabel; textSize = 14f; setTextColor(Ui.MUTED)
                layoutParams = LinearLayout.LayoutParams(dp(56), -2)
            })
            row.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 4; progress = count
                progressTintList = android.content.res.ColorStateList.valueOf(accent)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Ui.LINE)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            row.addView(TextView(this).apply {
                text = " $count/4"; textSize = 14f; setTextColor(Ui.INK)
            })
            stats.addView(row)
        }
        if (store.relapseHistoryMs.isNotEmpty()) {
            stats.addView(Ui.body(this,
                "سجل التعثر: ${store.relapseHistoryMs.size} مرة — آخرها " +
                    SimpleDateFormat("d MMMM yyyy", L10n.locale(this))
                        .format(Date(store.relapseHistoryMs.last())) +
                    ". القيام بعد التعثر انتصار.", 13f, Ui.MUTED))
        }
        content.addView(stats)
        content.addView(usageInsightsCard())
    }

    private fun pickStartDateTime() {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = store.streakStartMs }
        DatePickerDialog(this, { _, year, month, day ->
            TimePickerDialog(this, { _, hour, minute ->
                val chosen = java.util.Calendar.getInstance().apply {
                    set(year, month, day, hour, minute, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                if (chosen.timeInMillis > System.currentTimeMillis()) {
                    L10n.toast(this, "لا يمكن اختيار وقت في المستقبل", Toast.LENGTH_LONG)
                } else {
                    store.streakStartMs = chosen.timeInMillis
                    store.refreshBestStreak(System.currentTimeMillis())
                    L10n.toast(this, "تم ضبط بداية العدّاد", Toast.LENGTH_SHORT)
                    render()
                }
            }, cal.get(java.util.Calendar.HOUR_OF_DAY),
                cal.get(java.util.Calendar.MINUTE), false).show()
        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
            cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
    }

    @Deprecated("Legacy result API keeps the app dependency-free")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CUSTOM_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                java.io.File(filesDir, "block_custom.img").outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            store.blockImage = "custom"
            L10n.toast(this, "تم تعيين صورتك لشاشة الحظر", Toast.LENGTH_LONG)
            render()
        } catch (_: Exception) {
            L10n.toast(this, "تعذر قراءة الصورة", Toast.LENGTH_LONG)
        }
    }

    // ---------- Onboarding wizard ----------
    private fun renderOnboarding() {
        content.addView(Ui.title(this, "أهلًا بك في Find Your Self", 18f))
        content.addView(Ui.body(this,
            "تطبيقك الشخصي للحماية والتعافي. سنجهز كل شيء في دقائق: سببك، عدّادك، وحمايتك. " +
                "كل بياناتك تبقى على هاتفك، ولا يوجد حساب ولا خادم.",
            15f, Ui.MUTED))

        val whyCard = Ui.card(this)
        whyCard.addView(Ui.title(this, "١) لماذا بدأت؟"))
        whyCard.addView(Ui.body(this,
            if (store.whyIStarted.isBlank()) "اكتب سببك بكلماتك؛ سيظهر لك وقت الرغبة."
            else store.whyIStarted, 15f))
        whyCard.addView(Ui.ghostButton(this, if (store.whyIStarted.isBlank()) "اكتب سببك" else "تعديل السبب") {
            promptText("لماذا بدأت؟", store.whyIStarted) { text ->
                store.whyIStarted = text; render()
            }
        })
        content.addView(whyCard)

        val startCard = Ui.card(this)
        startCard.addView(Ui.title(this, "٢) من متى وأنت نظيف؟"))
        val streak = Counter.streakDays(store.streakStartMs, System.currentTimeMillis())
        startCard.addView(Ui.body(this, "عدّادك الحالي: $streak يوم. إن بدأت قبل اليوم عدّله:", 14f, Ui.MUTED))
        val startRow = Ui.row(this)
        listOf("اليوم" to 0L, "قبل ٧ أيام" to 7L, "قبل ٣٠ يومًا" to 30L, "قبل ٩٠ يومًا" to 90L)
            .forEach { (label, daysAgo) ->
                startRow.addView(Ui.chip(this, label, streak == daysAgo, accent) {
                    store.streakStartMs = System.currentTimeMillis() - daysAgo * Counter.DAY_MS
                    store.refreshBestStreak(System.currentTimeMillis())
                    render()
                })
            }
        startCard.addView(startRow)
        content.addView(startCard)

        val protectCard = Ui.card(this)
        protectCard.addView(Ui.title(this, "٣) فعّل حمايتك تلقائيًا"))
        protectCard.addView(Ui.body(this,
            "اضغط الزر وسيطلب التطبيق موافقات النظام واحدة تلو الأخرى " +
                "(إمكانية الوصول، الظهور فوق التطبيقات، بيانات الاستخدام، الإشعارات، مسؤول الجهاز)، " +
                "ثم يضبط حظر المواقع تلقائيًا بنفسه. لا نسخ ولا لصق ولا إعدادات يدوية.",
            14f, Ui.MUTED))
        protectCard.addView(Ui.primaryButton(this, "🛡️ تفعيل الحماية تلقائيًا", accent) {
            store.onboarded = true
            startProtectionSetup()
        })
        protectCard.addView(Ui.body(this,
            "أندرويد يشترط موافقتك على كل صلاحية من شاشات النظام؛ التطبيق لا يستطيع منحها لنفسه. " +
                "بعد الموافقات يتم كل الضبط تلقائيًا.",
            13f, Ui.MUTED))
        content.addView(protectCard)

        content.addView(Ui.primaryButton(this, "ابدأ رحلتك ✓", accent) {
            store.onboarded = true
            section = SECTION_HOME
            render()
        })
    }

    private fun adhkarCard(title: String, items: List<Content.Dhikr>): View {
        val card = Ui.card(this)
        card.addView(Ui.title(this, title))
        items.forEach { dhikr ->
            card.addView(Ui.body(this, "• ${dhikr.text}  (×${dhikr.count})", 14f))
            if (dhikr.note.isNotBlank()) {
                card.addView(Ui.body(this, dhikr.note, 12f, Ui.MUTED))
            }
        }
        return card
    }

    private fun usageAccessGranted(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun overlayGranted(): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    private fun isInstalled(pkg: String): Boolean = try {
        packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    // ---------- Helpers ----------
    private fun promptText(title: String, initial: String, onDone: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(initial)
            setSelection(text.length)
        }
        AlertDialog.Builder(this)
            .setTitle(L10n.tr(this, title))
            .setView(input)
            .setPositiveButton(L10n.tr(this, "حفظ")) { _, _ -> onDone(input.text.toString().trim()) }
            .setNegativeButton(L10n.tr(this, "إلغاء"), null)
            .show()
    }

    private fun promptPin(title: String, onDone: (String) -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
        }
        AlertDialog.Builder(this)
            .setTitle(L10n.tr(this, title))
            .setView(input)
            .setPositiveButton(L10n.tr(this, "تأكيد")) { _, _ -> onDone(input.text.toString()) }
            .setNegativeButton(L10n.tr(this, "إلغاء"), null)
            .show()
    }

    private fun privateDnsStatus(): String {
        if (Build.VERSION.SDK_INT < 28) return "غير متاح قبل Android 9"
        return when {
            ProtectionSetup.privateDnsConfigured(this) -> "مفعّل ✓"
            ProtectionSetup.privateDnsActiveName(this) != null -> "مفعّل بمزود آخر"
            else -> "غير مفعّل بعد"
        }
    }

    // ---------- One-tap automatic protection setup ----------
    private fun activateCard(): View {
        val card = Ui.card(this)
        card.addView(Ui.title(this, "🛡️ تفعيل الحماية"))
        val steps = listOf(
            "درع إمكانية الوصول (ريلز وكلمات)" to accessibilityEnabled(),
            "الظهور فوق التطبيقات (شاشة الحظر)" to overlayGranted(),
            "بيانات الاستخدام (حارس التطبيقات)" to usageAccessGranted(),
            "الإشعارات" to ProtectionSetup.notificationsGranted(this),
            "مسؤول الجهاز" to deviceAdminActive(),
            "حظر المواقع التلقائي" to ProtectionSetup.privateDnsConfigured(this)
        )
        steps.forEach { (label, done) ->
            card.addView(Ui.body(this, "${if (done) "✓" else "○"} $label", 13.5f,
                if (done) accent else Ui.MUTED))
        }
        card.addView(Ui.body(this,
            "اضغط الزر وسيفتح التطبيق شاشات موافقة النظام واحدة تلو الأخرى، ثم يضبط حظر المواقع " +
                "تلقائيًا بنفسه. لا نسخ ولا لصق.",
            13f, Ui.MUTED))
        card.addView(Ui.primaryButton(
            this,
            if (store.protectionActivated) "إعادة فحص وتفعيل الحماية" else "🛡️ تفعيل الحماية تلقائيًا",
            accent
        ) { startProtectionSetup() })
        return card
    }

    private fun startProtectionSetup() {
        store.setupInProgress = true
        store.setupSkippedSteps = emptySet()
        store.setupPendingStep = ""
        section = "protect_permissions"
        advanceSetup()
    }

    private fun advanceSetup() {
        if (!store.setupInProgress) return
        when (val step = ProtectionSetup.nextStep(this, store.setupSkippedSteps)) {
            ProtectionSetup.Step.DONE -> finishProtectionSetup()
            else -> launchSetupStep(step)
        }
    }

    private fun launchSetupStep(step: ProtectionSetup.Step) {
        store.setupPendingStep = step.name
        try {
            when (step) {
                ProtectionSetup.Step.ACCESSIBILITY -> {
                    L10n.toast(this,
                        "فعّل خدمة «Find Your Self — الحماية» ثم ارجع للتطبيق",
                        Toast.LENGTH_LONG)
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                ProtectionSetup.Step.OVERLAY -> {
                    L10n.toast(this, "اسمح بالظهور فوق التطبيقات ثم ارجع",
                        Toast.LENGTH_LONG)
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    ))
                }
                ProtectionSetup.Step.USAGE -> {
                    L10n.toast(this, "اسمح بالوصول لبيانات الاستخدام ثم ارجع",
                        Toast.LENGTH_LONG)
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                ProtectionSetup.Step.NOTIFICATIONS -> {
                    if (Build.VERSION.SDK_INT >= 33) {
                        requestPermissions(
                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                            REQUEST_NOTIFICATIONS
                        )
                    } else {
                        store.setupPendingStep = ""
                        advanceSetup()
                    }
                }
                ProtectionSetup.Step.DEVICE_ADMIN -> {
                    L10n.toast(this, "فعّل مسؤول الجهاز ثم ارجع",
                        Toast.LENGTH_LONG)
                    startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(
                            DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                            ComponentName(this@MainActivity, AdminReceiver::class.java)
                        )
                        putExtra(
                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            L10n.tr(this@MainActivity, "يساعد في حماية التطبيق من الإيقاف السريع أثناء الوضع الصارم.")
                        )
                    })
                }
                ProtectionSetup.Step.PRIVATE_DNS -> startDnsAutomation()
                ProtectionSetup.Step.DONE -> finishProtectionSetup()
            }
        } catch (_: Exception) {
            store.setupPendingStep = ""
            store.setupInProgress = false
            L10n.toast(this,
                "تعذّر فتح شاشة النظام لهذه الخطوة — حاول مرة أخرى",
                Toast.LENGTH_LONG)
            render()
        }
    }

    private fun startDnsAutomation() {
        store.dnsAutoPending = true
        store.dnsAutoStatus = "pending"
        store.dnsAutoDeadlineMs = System.currentTimeMillis() + 90_000L
        L10n.toast(this,
            "سيضبط التطبيق حظر المواقع تلقائيًا الآن — اترك شاشة الإعدادات مفتوحة",
            Toast.LENGTH_LONG)
        var launched = false
        for (intent in ProtectionSetup.privateDnsSettingsIntents()) {
            try {
                startActivity(intent)
                launched = true
                break
            } catch (_: Exception) {
                // try next candidate
            }
        }
        if (!launched) {
            store.dnsAutoPending = false
            store.dnsAutoStatus = "failed"
            store.setupPendingStep = ""
            store.setupInProgress = false
            L10n.toast(this, "تعذّر فتح إعدادات الشبكة — حاول مرة أخرى",
                Toast.LENGTH_LONG)
            render()
        }
    }

    /** Called on resume: continue the sequential setup or offer retry. */
    private fun handleSetupReturn() {
        if (!store.setupInProgress) return
        val pending = store.setupPendingStep
        if (pending.isEmpty()) return
        val step = runCatching {
            ProtectionSetup.Step.valueOf(pending)
        }.getOrNull() ?: return
        if (step == ProtectionSetup.Step.NOTIFICATIONS) return // callback handles it
        store.setupPendingStep = ""
        if (step == ProtectionSetup.Step.PRIVATE_DNS) {
            when {
                ProtectionSetup.privateDnsConfigured(this) -> advanceSetup()
                store.dnsAutoStatus == "done" -> advanceSetup()
                else -> {
                    // Back in the app before automation finished: interrupted.
                    store.dnsAutoPending = false
                    if (store.dnsAutoStatus == "pending") store.dnsAutoStatus = "failed"
                    store.setupInProgress = false
                    L10n.toast(this,
                        "لم يكتمل الإعداد التلقائي — اضغط «تفعيل الحماية» للمحاولة مرة أخرى",
                        Toast.LENGTH_LONG)
                }
            }
            return
        }
        if (ProtectionSetup.isStepDone(this, step)) {
            advanceSetup()
        } else {
            store.setupInProgress = false
            val skippable = step == ProtectionSetup.Step.DEVICE_ADMIN ||
                step == ProtectionSetup.Step.NOTIFICATIONS
            val builder = AlertDialog.Builder(this)
                .setTitle(L10n.tr(this, "لم تكتمل هذه الخطوة"))
                .setMessage(L10n.tr(this,
                    "الحماية تحتاج هذه الموافقة من شاشة النظام. " +
                        "اضغط «حاول مرة أخرى» وسنفتحها لك من جديد."
                ))
                .setPositiveButton(L10n.tr(this, "حاول مرة أخرى")) { _, _ -> startProtectionSetup() }
                .setNegativeButton(L10n.tr(this, "لاحقًا"), null)
            if (skippable) {
                builder.setNeutralButton(L10n.tr(this, "تخطي هذه الخطوة")) { _, _ ->
                    store.setupSkippedSteps = store.setupSkippedSteps + step.name
                    store.setupInProgress = true
                    advanceSetup()
                }
            }
            builder.show()
        }
    }

    private fun finishProtectionSetup() {
        store.setupInProgress = false
        store.setupPendingStep = ""
        store.protectionActivated = true
        store.protectionMode = "block"
        store.blockReels = true
        store.blockKeywords = true
        if (usageAccessGranted() && overlayGranted()) {
            store.appGuardEnabled = true
            try { AppGuardService.start(this) } catch (_: Exception) { }
        }
        section = SECTION_PROTECT
        L10n.toast(this, "تم تفعيل الحماية ✓", Toast.LENGTH_LONG)
        render()
    }

    private fun accessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(packageName)
    }

    private fun deviceAdminActive(): Boolean {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return dpm.isAdminActive(ComponentName(this, AdminReceiver::class.java))
    }

    private fun formatDateTime(ms: Long): String =
        SimpleDateFormat("d MMMM yyyy, h:mm a", L10n.locale(this)).format(Date(ms))

    private fun dp(v: Int): Int = Ui.dp(this, v)


    // ---------- Navigation drawer & hierarchy (0.1.4) ----------
    private data class NavEntry(
        val section: String, val icon: String,
        val ar: String, val en: String, val es: String,
        val subAr: String = "", val subEn: String = "", val subEs: String = ""
    ) {
        fun label(a: MainActivity) = a.t(ar, en, es)
        fun subtitle(a: MainActivity) = a.t(subAr, subEn, subEs)
    }

    private fun lang(): String = L10n.resolve(store.language, Locale.getDefault().language)

    fun t(ar: String, en: String, es: String): String = when (lang()) {
        "en" -> en; "es" -> es; else -> ar
    }

    private fun isRtl(): Boolean = lang() == "ar"

    private fun drawerGroups(): List<Pair<String, List<NavEntry>>> = listOf(
        "" to listOf(
            NavEntry(SECTION_HOME, "home", "الرئيسية", "Home", "Inicio")
        ),
        t("الحماية", "Protection", "Protección") to listOf(
            NavEntry("protect_profiles", "layers", "ملفات الحماية", "Protection profiles", "Perfiles de protección",
                "جداول وحدود ومفاتيح لكل ملف", "Schedules, limits and switches", "Horarios, límites e interruptores"),
            NavEntry("protect_reels", "play", "الريلز والشورتس", "Reels & Shorts", "Reels y Shorts",
                "حظر أقسام الفيديو القصير", "Block short-video sections", "Bloquear vídeos cortos"),
            NavEntry("protect_keywords", "key", "الكلمات والمواقع", "Keywords & websites", "Palabras y sitios",
                "حظر المواقع وقائمتك المخفية", "Site blocking and your hidden list", "Bloqueo de sitios y tu lista oculta"),
            NavEntry("protect_apps", "grid", "التطبيقات الخطرة", "Risky apps", "Apps de riesgo",
                "حارس التطبيقات التي تختارها", "Guard for apps you choose", "Guardián de tus apps"),
            NavEntry("protect_night", "moon", "الحماية الليلية", "Night protection", "Protección nocturna",
                "تشديد تلقائي في ساعات الخطر", "Automatic tightening at risky hours", "Refuerzo en horas de riesgo")
        ),
        t("التركيز", "Focus", "Enfoque") to listOf(
            NavEntry("protect_focus", "target", "جلسة تركيز", "Focus session", "Sesión de enfoque",
                "بومودورو واستراحة قصيرة", "Pomodoro and a short break", "Pomodoro y pausa corta"),
            NavEntry("protect_strict", "lock", "الوضع الصارم", "Strict mode", "Modo estricto",
                "قفل الحماية لمدة وطريقة فتح", "Lock protection with an unlock method", "Bloquea la protección")
        ),
        t("التعافي", "Recovery", "Recuperación") to listOf(
            NavEntry(SECTION_TASKS, "checklist", "المهام", "Daily tasks", "Tareas diarias"),
            NavEntry(SECTION_PROGRESS, "chart", "التقدم والشهادات", "Progress & certificates", "Progreso y certificados"),
            NavEntry(SECTION_WHY, "heart", "لماذا بدأت؟", "Why I started", "Por qué empecé"),
            NavEntry(SECTION_URGE, "bolt", "رغبة الآن", "Urge now", "Impulso ahora")
        ),
        t("الإعدادات", "Settings", "Ajustes") to listOf(
            NavEntry("settings_appearance", "palette", "المظهر", "Appearance", "Apariencia",
                "الأسود والأبيض والأساليب والألوان", "Themes, styles and colors", "Temas, estilos y colores"),
            NavEntry("settings_language", "globe", "اللغة", "Language", "Idioma",
                "العربية والإنجليزية والإسبانية", "Arabic, English, Spanish", "Árabe, inglés, español"),
            NavEntry("settings_block", "image", "شاشة الحظر", "Block screen", "Pantalla de bloqueo",
                "صورة ورسالة التشجيع", "Image and encouragement", "Imagen y mensaje"),
            NavEntry("settings_lock", "eye", "القفل والتمويه", "Lock & disguise", "Bloqueo y disfraz",
                "رمز القفل والاسم والأيقونة", "PIN, name and icon", "PIN, nombre e icono"),
            NavEntry("settings_permissions", "shield", "الأذونات", "Permissions", "Permisos",
                "حالة الحماية وتفعيلها تلقائيًا", "Protection status and setup", "Estado y activación"),
            NavEntry("settings_help", "help", "الخصوصية والمساعدة", "Privacy & help", "Privacidad y ayuda"),
            NavEntry("settings_about", "info", "حول", "About", "Acerca de")
        )
    )

    private fun allEntries(): List<NavEntry> = drawerGroups().flatMap { it.second }

    private fun sectionTitle(key: String): String = when (key) {
        SECTION_HOME, SECTION_ONBOARD -> "Find Your Self"
        SECTION_PROTECT -> t("الحماية", "Protection", "Protección")
        SECTION_SETTINGS -> t("الإعدادات", "Settings", "Ajustes")
        else -> allEntries().firstOrNull { it.section == key }?.label(this)
            ?: "Find Your Self"
    }

    private fun parentSection(key: String): String = when {
        key.startsWith("protect_") || key == SECTION_PROTECT -> SECTION_PROTECT
        key.startsWith("settings_") || key == SECTION_SETTINGS -> SECTION_SETTINGS
        key == SECTION_WHY || key == SECTION_URGE -> SECTION_PROGRESS
        else -> key
    }

    private fun goTo(key: String) {
        section = key
        closeDrawer()
        render()
    }

    private fun buildDrawer() {
        val panel = drawerPanel ?: return
        panel.removeAllViews()
        panel.background = Ui.rounded(Ui.PAPER, 0, this)
        panel.layoutDirection =
            if (isRtl()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -1)
            isFillViewport = true
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // Header: app name, recovery days, protection status
        val now = System.currentTimeMillis()
        val days = Counter.streakDays(store.streakStartMs, now)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.gradient(accent, 0, this@MainActivity)
            setPadding(dp(20), dp(26), dp(20), dp(18))
        }
        head.addView(TextView(this).apply {
            text = "Find Your Self"; textSize = 18f
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        head.addView(TextView(this).apply {
            text = t("يوم $days من التعافي", "Day $days of recovery", "Día $days de recuperación")
            textSize = 13f; setTextColor(0xFFE6F2EA.toInt())
            setPadding(0, dp(4), 0, 0)
        })
        val statusText = when {
            store.isStrictActive(now) ->
                t("الوضع الصارم مفعّل", "Strict mode on", "Modo estricto activo")
            accessibilityEnabled() ->
                t("الحماية مفعّلة ✓", "Protection on ✓", "Protección activa ✓")
            else -> t("الحماية غير مفعّلة بعد", "Protection not on yet", "Protección aún no activa")
        }
        head.addView(TextView(this).apply {
            text = statusText; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = Ui.rounded(0x33FFFFFF, 999, this@MainActivity)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) }
        })
        body.addView(head)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(18))
        }
        drawerGroups().forEach { (group, entries) ->
            if (group.isNotEmpty()) {
                list.addView(TextView(this).apply {
                    text = group; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Ui.MUTED)
                    setPadding(dp(10), dp(14), dp(10), dp(6))
                })
            }
            entries.forEach { entry -> list.addView(drawerRow(entry)) }
        }
        body.addView(list)
        scroll.addView(body)
        panel.addView(scroll)
    }

    private fun drawerRow(entry: NavEntry): View {
        val selected = section == entry.section
        val row = Ui.row(this).apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = if (selected)
                Ui.rounded(Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    16, this@MainActivity)
            else Ui.rounded(Color.TRANSPARENT, 16, this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(2) }
            isClickable = true
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                goTo(entry.section)
            }
        }
        row.addView(NavIconView(this, entry.icon).apply {
            color = if (selected) accent else Ui.MUTED
            layoutParams = LinearLayout.LayoutParams(dp(23), dp(23)).apply { marginEnd = dp(12) }
        })
        row.addView(TextView(this).apply {
            text = entry.label(this@MainActivity)
            textSize = 14f
            typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(if (selected) accent else Ui.INK)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (selected) row.addView(TextView(this).apply {
            text = "●"; textSize = 8f; setTextColor(accent)
        })
        return row
    }

    private fun drawerOffset(): Float {
        val w = drawerPanel?.width?.takeIf { it > 0 } ?: dp(322)
        return if (isRtl()) w.toFloat() else -w.toFloat()
    }

    private fun openDrawer() {
        val panel = drawerPanel ?: return
        val scrim = drawerScrim ?: return
        buildDrawer()
        drawerOpen = true
        panel.visibility = View.VISIBLE
        scrim.visibility = View.VISIBLE
        panel.translationX = drawerOffset()
        panel.animate().translationX(0f).setDuration(240).start()
        scrim.animate().alpha(1f).setDuration(240).start()
    }

    private fun closeDrawer() {
        val panel = drawerPanel ?: return
        val scrim = drawerScrim ?: return
        if (!drawerOpen && panel.visibility != View.VISIBLE) return
        drawerOpen = false
        panel.animate().translationX(drawerOffset()).setDuration(200)
            .withEndAction { panel.visibility = View.GONE }.start()
        scrim.animate().alpha(0f).setDuration(200)
            .withEndAction { scrim.visibility = View.GONE }.start()
    }

    /** Edge swipe from the start side opens the drawer; swipe back closes. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        val width = resources.displayMetrics.widthPixels
        val edge = dp(26).toFloat()
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                edgeDownX = if (isRtl()) {
                    if (ev.x > width - edge) ev.x else -1f
                } else {
                    if (ev.x < edge) ev.x else -1f
                }
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (edgeDownX >= 0f && !drawerOpen) {
                    val moved = if (isRtl()) edgeDownX - ev.x else ev.x - edgeDownX
                    if (moved > dp(56)) { openDrawer(); edgeDownX = -1f }
                }
            }
            android.view.MotionEvent.ACTION_UP,
            android.view.MotionEvent.ACTION_CANCEL -> edgeDownX = -1f
        }
        return super.dispatchTouchEvent(ev)
    }

    @Deprecated("Back handling for drawer/sub-screens")
    override fun onBackPressed() {
        when {
            drawerOpen -> closeDrawer()
            section in PROTECT_SUBS || section in SETTINGS_SUBS ->
                goTo(parentSection(section))
            section == SECTION_ONBOARD -> goTo(SECTION_HOME)
            section == SECTION_WHY || section == SECTION_URGE ||
                section == SECTION_TASKS || section == SECTION_PROGRESS ||
                section == SECTION_PROTECT || section == SECTION_SETTINGS ->
                goTo(SECTION_HOME)
            else -> super.onBackPressed()
        }
    }

    private fun subHeader(title: String, parent: String) {
        val row = Ui.row(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        }
        row.addView(TextView(this).apply {
            text = if (isRtl()) "›" else "‹"
            textSize = 26f; gravity = Gravity.CENTER
            setTextColor(accent); typeface = Typeface.DEFAULT_BOLD
            background = Ui.rounded(Ui.CARD, 999, this@MainActivity, Ui.LINE)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
            isClickable = true
            contentDescription = t("رجوع", "Back", "Atrás")
            setOnClickListener { goTo(parent) }
        })
        row.addView(TextView(this).apply {
            text = title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Ui.INK)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        content.addView(row)
    }

    private fun menuCard(entries: List<NavEntry>) {
        val card = Ui.card(this)
        card.setPadding(dp(8), dp(6), dp(8), dp(6))
        entries.forEachIndexed { index, entry ->
            val row = Ui.row(this).apply {
                setPadding(dp(10), dp(12), dp(10), dp(12))
                isClickable = true
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    goTo(entry.section)
                }
            }
            row.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = Ui.rounded(
                    Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    14, this@MainActivity)
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                addView(NavIconView(this@MainActivity, entry.icon).apply {
                    color = accent
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                })
            })
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            texts.addView(TextView(this).apply {
                text = entry.label(this@MainActivity)
                textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Ui.INK)
            })
            if (entry.subtitle(this).isNotEmpty()) texts.addView(TextView(this).apply {
                text = entry.subtitle(this@MainActivity)
                textSize = 12f; setTextColor(Ui.MUTED)
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(texts)
            row.addView(TextView(this).apply {
                text = if (isRtl()) "‹" else "›"
                textSize = 20f; setTextColor(Ui.MUTED)
            })
            card.addView(row)
            if (index < entries.lastIndex) card.addView(View(this).apply {
                setBackgroundColor(Ui.LINE)
                layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
                    marginStart = dp(64); marginEnd = dp(10)
                }
            })
        }
        content.addView(card)
    }

    private fun renderProtectionIndex() {
        content.addView(Ui.title(this, t("الحماية", "Protection", "Protección"), 18f))
        val status = Ui.card(this)
        val now = System.currentTimeMillis()
        status.addView(Ui.body(this,
            t("درع إمكانية الوصول: ", "Accessibility shield: ", "Escudo de accesibilidad: ") +
                if (accessibilityEnabled()) "✓" else "—" +
                t("  •  حظر المواقع: ", "  •  Site blocking: ", "  •  Bloqueo de sitios: ") +
                privateDnsStatus() +
                t("  •  مرات الحظر: ${store.blockCount}",
                    "  •  Blocks so far: ${store.blockCount}",
                    "  •  Bloqueos: ${store.blockCount}"),
            13f, Ui.MUTED))
        if (store.isStrictActive(now)) status.addView(Ui.body(this,
            t("الوضع الصارم مفعّل حتى ${formatDateTime(store.strictUntilMs)}",
                "Strict mode until ${formatDateTime(store.strictUntilMs)}",
                "Modo estricto hasta ${formatDateTime(store.strictUntilMs)}"),
            13f, accent))
        content.addView(status)
        val groups = drawerGroups()
        menuCard(groups[1].second + groups[2].second)
    }

    private fun renderSettingsIndex() {
        content.addView(Ui.title(this, t("الإعدادات", "Settings", "Ajustes"), 18f))
        menuCard(drawerGroups()[4].second)
    }

    private fun languageCard(): View {
        val card = Ui.card(this)
        card.addView(Ui.title(this, t("لغة التطبيق", "App language", "Idioma de la app")))
        card.addView(Ui.body(this,
            t("اختر لغة التطبيق. المحتوى الديني يبقى بالعربية مع مصادره.",
                "Choose the language for menus and navigation. Religious content stays in Arabic with its sources.",
                "Elige el idioma de menús y navegación. El contenido religioso permanece en árabe con sus fuentes."),
            13f, Ui.MUTED))
        var row: LinearLayout? = null
        listOf("" to t("النظام", "System", "Sistema"),
            "ar" to "العربية", "en" to "English", "es" to "Español")
            .forEachIndexed { index, (code, label) ->
                if (index % 2 == 0) { row = Ui.row(this); card.addView(row) }
                row?.addView(Ui.chip(this, label, store.language == code, accent) {
                    store.language = code
                    render()
                })
            }
        return card
    }

    private fun renderWhy() {
        subHeader(sectionTitle(SECTION_WHY), SECTION_PROGRESS)
        val card = Ui.card(this)
        card.addView(Ui.title(this, "لماذا بدأت؟"))
        card.addView(Ui.body(this,
            if (store.whyIStarted.isBlank())
                "اكتب سببك بكلماتك؛ سيظهر لك هنا ووقت الرغبة ليذكّرك بهدفك."
            else store.whyIStarted, 15f))
        card.addView(Ui.ghostButton(this,
            if (store.whyIStarted.isBlank()) "اكتب سببك" else "تعديل") {
            promptText("لماذا بدأت؟", store.whyIStarted) { text ->
                store.whyIStarted = text
                render()
            }
        })
        card.addView(Ui.primaryButton(this, "⚡ رغبة الآن — خطة طوارئ", 0xFFB3261E.toInt()) {
            goTo(SECTION_URGE)
        })
        content.addView(card)
    }

    companion object {
        const val EXTRA_UNLOCKED = "unlocked"
        const val EXTRA_OPEN_TASKS = "open_tasks"
        const val EXTRA_OPEN_PROTECT = "open_protect"
        private const val SECTION_HOME = "home"
        private const val SECTION_TASKS = "tasks"
        private const val SECTION_PROTECT = "protect"
        private const val SECTION_SETTINGS = "settings"
        private const val SECTION_ONBOARD = "onboard"
        private const val SECTION_PROGRESS = "progress"
        private const val REQUEST_CUSTOM_IMAGE = 41
        private const val REQUEST_NOTIFICATIONS = 7
        private const val SECTION_URGE = "urge"
        private const val SECTION_WHY = "why"
        private val PROTECT_SUBS = setOf(
            "protect_profiles", "protect_reels", "protect_keywords",
            "protect_apps", "protect_night", "protect_focus",
            "protect_strict", "protect_permissions")
        private val SETTINGS_SUBS = setOf(
            "settings_appearance", "settings_language", "settings_block",
            "settings_lock", "settings_permissions", "settings_help",
            "settings_about")
    }
}
