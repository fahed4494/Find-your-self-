package com.findyourself.app

/**
 * Decides whether an editable field is a *search* context.
 *
 * Fahed's clarification: typing in chats, DMs, comments, or any normal
 * composer must never trigger the block screen, and ordinary visible
 * chat/feed text is not scanned. Keyword blocking happens only while a
 * pornographic term is being entered in an identifiable search or
 * browser address field, so it is stopped before results can appear.
 *
 * This is a pure, unit-testable heuristic over the field metadata that
 * Accessibility exposes (hint, content description, view id, class).
 * It deliberately fails closed *against* blocking: when a field cannot
 * be identified as search/address, it is not a search context.
 */
object SearchContext {

    data class Field(
        val packageName: String,
        val hintText: String? = null,
        val contentDescription: String? = null,
        val viewIdResourceName: String? = null,
        val className: String? = null,
        val isEditable: Boolean = true
    )

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
        "com.microsoft.emmx", "com.sec.android.app.sbrowser",
        "com.opera.browser", "com.opera.mini.native"
    )
    const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"

    /** Apps whose identifiable search field (only) is keyword-checked. */
    val SEARCHABLE_PACKAGES = BROWSER_PACKAGES + GOOGLE_SEARCH_PACKAGE + setOf(
        "com.google.android.youtube",
        "com.instagram.android", "com.facebook.katana", "com.facebook.lite",
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.twitter.android", "com.reddit.frontpage", "com.pinterest",
        "org.telegram.messenger", "org.telegram.plus", "tw.nekomimi.nekogram"
    )

    fun isBrowserOrGoogleSearch(packageName: String): Boolean =
        packageName in BROWSER_PACKAGES || packageName == GOOGLE_SEARCH_PACKAGE

    /**
     * If [addressText] is a browser image-search URL (Google Images
     * `tbm=isch` / `udm=2`, Bing `/images/search`, DuckDuckGo
     * `ia=images`, Yandex `/images/search`, etc.), returns its decoded
     * search query; otherwise null. The caller blocks when that query
     * contains a blocked term, so tapping Images after a blocked
     * search cannot reveal site names or thumbnails. This only ever
     * inspects the browser address/query field, never page content.
     */
    fun imageSearchQuery(addressText: String): String? {
        val text = addressText.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        val isImageSearch = IMAGE_SEARCH_MARKERS.any { it in lower }
        if (!isImageSearch) return null
        return extractQueryParameter(text) ?: text
    }

    /** Decoded `q=`/`query=`/`search_query=`/`p=`/`text=` parameter. */
    fun extractQueryParameter(urlOrQuery: String): String? {
        val queryPart = urlOrQuery.substringAfter('?', urlOrQuery)
            .substringBefore('#')
        for (pair in queryPart.split('&')) {
            val name = pair.substringBefore('=', "").lowercase()
            if (name in QUERY_PARAMETER_NAMES) {
                val value = pair.substringAfter('=', "")
                if (value.isNotBlank()) return percentDecode(value)
            }
        }
        return null
    }

    fun percentDecode(value: String): String {
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '+' -> { bytes.add(' '.code.toByte()); i++ }
                c == '%' && i + 2 < value.length -> {
                    val hex = value.substring(i + 1, i + 3).toIntOrNull(16)
                    if (hex != null) {
                        bytes.add(hex.toByte()); i += 3
                    } else {
                        bytes.addAll(c.toString().toByteArray(Charsets.UTF_8).toList()); i++
                    }
                }
                else -> {
                    bytes.addAll(c.toString().toByteArray(Charsets.UTF_8).toList()); i++
                }
            }
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }

    private val IMAGE_SEARCH_MARKERS = listOf(
        "tbm=isch", "udm=2", "/images/search", "ia=images", "iax=images",
        "images/search", "/imgres", "image-search", "images?q=",
        "searchbyimage", "tbm=vid"
    )

    private val QUERY_PARAMETER_NAMES = setOf(
        "q", "query", "search_query", "p", "text", "keyword", "search"
    )

    fun isSearchContext(field: Field): Boolean {
        if (field.packageName !in SEARCHABLE_PACKAGES) return false

        val hint = field.hintText.orEmpty().lowercase()
        val description = field.contentDescription.orEmpty().lowercase()
        val viewId = field.viewIdResourceName.orEmpty().lowercase()
        val className = field.className.orEmpty().lowercase()
        val label = "$hint $description"

        // Chat/message/comment composers are never search contexts,
        // even inside an otherwise searchable app (Instagram DMs,
        // Telegram chats, YouTube comments, Facebook Messenger-style
        // inputs). This guard runs first on purpose.
        if (COMPOSER_LABEL_HINTS.any { it in label }) return false
        if (COMPOSER_VIEW_ID_HINTS.any { it in viewId }) return false

        // Browser address bar may be exposed as a non-editable URL
        // label when collapsed; it is still an address context.
        val addressViewId = ADDRESS_VIEW_ID_HINTS.any { it in viewId }
        if (!field.isEditable) {
            return field.packageName in BROWSER_PACKAGES && addressViewId
        }

        if (addressViewId) return true
        if (SEARCH_VIEW_ID_HINTS.any { it in viewId }) return true
        if ("searchview" in className) return true
        if (SEARCH_LABEL_HINTS.any { it in label }) return true

        // Google Search's editable field is its query box. Browsers are
        // not given this pass: web-page forms (logins, web chat, normal
        // site inputs) must not be treated as the address bar, so a
        // browser field needs an explicit search/address signal above.
        if (field.packageName == GOOGLE_SEARCH_PACKAGE) return true

        return false
    }

    private val SEARCH_LABEL_HINTS = listOf(
        // English
        "search", "search or type", "type a url", "enter url",
        "web address", "address bar", "search the web",
        // Arabic
        "بحث", "ابحث", "البحث", "ابحث في", "بحث في",
        "عنوان الويب", "اكتب عنوان", "رابط الموقع",
        // Spanish
        "buscar", "búsqueda", "busqueda", "buscar en",
        "dirección web", "direccion web", "escribe una url"
    )

    private val SEARCH_VIEW_ID_HINTS = listOf(
        "search", "omnibox", "query", "search_box", "searchbox",
        "search_input", "search_field", "searchfield", "search_edit",
        "search_bar", "searchbar"
    )

    private val ADDRESS_VIEW_ID_HINTS = listOf(
        "omnibox", "url_bar", "urlbar", "address_bar", "addressbar",
        "location_bar", "locationbar", "url_field", "address_field"
    )

    private val COMPOSER_LABEL_HINTS = listOf(
        // English
        "message", "type a message", "send a message", "comment",
        "add a comment", "reply", "write a reply", "chat",
        "what's on your mind", "create a post", "write something",
        // Arabic
        "رسالة", "اكتب رسالة", "تعليق", "أضف تعليق", "اضف تعليق",
        "رد على", "اكتب رد", "محادثة", "بم تفكر", "اكتب شيئا", "اكتب شيئًا",
        // Spanish
        "mensaje", "escribe un mensaje", "comentario",
        "añade un comentario", "anade un comentario", "responder",
        "escribe una respuesta", "qué estás pensando", "que estas pensando"
    )

    private val COMPOSER_VIEW_ID_HINTS = listOf(
        "composer", "message_input", "messageinput", "chat_input",
        "chatinput", "comment_input", "commentinput", "reply_input",
        "replyinput", "message_edit", "messageedit", "input_message",
        "edit_message", "message_box", "messagebox"
    )
}
