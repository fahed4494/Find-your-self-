package com.findyourself.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Search-context classification: keyword blocking must fire only in
 * identifiable search/address fields, never while typing in chats,
 * DMs, comments, or other normal composers.
 */
class SearchContextTest {

    private fun field(
        pkg: String,
        hint: String? = null,
        description: String? = null,
        viewId: String? = null,
        className: String? = "android.widget.EditText",
        editable: Boolean = true
    ) = SearchContext.Field(pkg, hint, description, viewId, className, editable)

    // ---- Chat / composer typing: never a search context ----

    @Test
    fun whatsAppChatInputIsNotSearch() {
        assertFalse(
            SearchContext.isSearchContext(
                field("com.whatsapp", hint = "Message", viewId = "com.whatsapp:id/entry")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("com.whatsapp", hint = "بحث", viewId = "com.whatsapp:id/search")
            )
        )
    }

    @Test
    fun telegramChatComposerIsNotSearch() {
        assertFalse(
            SearchContext.isSearchContext(
                field("org.telegram.messenger", hint = "Message")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("org.telegram.messenger", hint = "رسالة")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("org.telegram.messenger", hint = "Mensaje")
            )
        )
    }

    @Test
    fun instagramDmAndCommentAreNotSearch() {
        assertFalse(
            SearchContext.isSearchContext(
                field("com.instagram.android", hint = "Message...")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field(
                    "com.instagram.android",
                    hint = "Add a comment...",
                    viewId = "com.instagram.android:id/comment_input"
                )
            )
        )
    }

    @Test
    fun youtubeCommentAndFacebookComposerAreNotSearch() {
        assertFalse(
            SearchContext.isSearchContext(
                field("com.google.android.youtube", hint = "Add a comment...")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("com.facebook.katana", hint = "What's on your mind?")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("com.facebook.katana", hint = "بم تفكر؟")
            )
        )
    }

    @Test
    fun discordAndSnapchatAreNotKeywordChecked() {
        assertFalse(
            SearchContext.isSearchContext(
                field("com.discord", hint = "Search")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("com.snapchat.android", hint = "Search")
            )
        )
    }

    @Test
    fun unidentifiedFieldFailsClosedAgainstBlocking() {
        // No hint/view-id signal in a social app: not identifiable as
        // search, so typing there must not block.
        assertFalse(
            SearchContext.isSearchContext(field("com.instagram.android"))
        )
        assertFalse(
            SearchContext.isSearchContext(field("org.telegram.messenger"))
        )
        // A generic web-page form field in Chrome is not the omnibox.
        assertFalse(
            SearchContext.isSearchContext(
                field("com.android.chrome", hint = "Email address")
            )
        )
        assertFalse(
            SearchContext.isSearchContext(
                field("com.android.chrome", hint = "Type a message")
            )
        )
    }

    // ---- Search / address fields: block context ----

    @Test
    fun browserOmniboxIsSearch() {
        assertTrue(
            SearchContext.isSearchContext(
                field(
                    "com.android.chrome",
                    hint = "Search or type web address",
                    viewId = "com.android.chrome:id/url_bar"
                )
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field(
                    "com.android.chrome",
                    viewId = "com.android.chrome:id/url_bar",
                    editable = false
                )
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("org.mozilla.firefox", hint = "Search or enter address")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.sec.android.app.sbrowser", hint = "بحث أو كتابة عنوان الويب")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.brave.browser", hint = "Buscar o escribir dirección web")
            )
        )
    }

    @Test
    fun googleSearchQueryBoxIsSearch() {
        assertTrue(
            SearchContext.isSearchContext(
                field("com.google.android.googlequicksearchbox", hint = "Search")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.google.android.googlequicksearchbox")
            )
        )
    }

    @Test
    fun socialSearchFieldsAreSearch() {
        assertTrue(
            SearchContext.isSearchContext(
                field("com.google.android.youtube", hint = "Search YouTube")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.instagram.android", hint = "Search")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.instagram.android", hint = "بحث")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.facebook.katana", hint = "Search Facebook")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.zhiliaoapp.musically", hint = "Buscar")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.twitter.android", hint = "Search")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.reddit.frontpage", hint = "Search Reddit")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("com.pinterest", hint = "Search for ideas")
            )
        )
    }

    @Test
    fun telegramSearchFieldOnlyIsSearch() {
        assertTrue(
            SearchContext.isSearchContext(
                field("org.telegram.messenger", hint = "Search")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field("org.telegram.messenger", hint = "بحث")
            )
        )
        assertTrue(
            SearchContext.isSearchContext(
                field(
                    "org.telegram.messenger",
                    viewId = "org.telegram.messenger:id/search_field"
                )
            )
        )
    }

    @Test
    fun imageSearchUrlsExposeDecodedQuery() {
        assertEquals(
            "blocked example",
            SearchContext.imageSearchQuery(
                "https://www.google.com/search?q=blocked+example&tbm=isch"
            )
        )
        assertEquals(
            "blocked example",
            SearchContext.imageSearchQuery(
                "https://www.google.com/search?udm=2&q=blocked%20example"
            )
        )
        assertEquals(
            "blocked example",
            SearchContext.imageSearchQuery(
                "https://www.bing.com/images/search?q=blocked+example"
            )
        )
        assertEquals(
            "blocked example",
            SearchContext.imageSearchQuery(
                "https://duckduckgo.com/?q=blocked+example&ia=images"
            )
        )
        // Ordinary web search / normal pages are not image search.
        assertNull(
            SearchContext.imageSearchQuery(
                "https://www.google.com/search?q=blocked+example"
            )
        )
        assertNull(SearchContext.imageSearchQuery("https://example.com/news"))
        assertNull(SearchContext.imageSearchQuery(""))
    }

    @Test
    fun percentDecodeHandlesEncodedQueries() {
        assertEquals("a b c", SearchContext.percentDecode("a+b%20c"))
        assertEquals("100%", SearchContext.percentDecode("100%25"))
    }

    @Test
    fun searchViewClassIsSearch() {
        assertTrue(
            SearchContext.isSearchContext(
                field(
                    "com.reddit.frontpage",
                    className = "androidx.appcompat.widget.SearchView"
                )
            )
        )
    }
}
