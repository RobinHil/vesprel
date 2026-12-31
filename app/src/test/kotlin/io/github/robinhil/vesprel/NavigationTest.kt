package io.github.robinhil.vesprel

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate.LoadRequest
import org.robolectric.RobolectricTestRunner

/** What the engine does with a link. The session is real but never opened: nothing is loaded. */
@RunWith(RobolectricTestRunner::class)
class NavigationTest {
    private val session = RecordingSession()
    private val inBrowser = mutableListOf<String>()
    private val navigation = Navigation { inBrowser += it }

    @Test
    fun `a link to a new window is loaded here, on behalf of the page and not of the user`() {
        val answer = navigation.onLoadRequest(session, request(SIGN_IN, NEW_WINDOW))

        assertEquals(AllowOrDeny.DENY, answer?.poll(0))
        assertEquals(
            listOf(GeckoSession.Loader().uri(SIGN_IN).referrer(session)),
            session.loaded
        )
        assertEquals(emptyList<String>(), inBrowser)
    }

    @Test
    fun `a link to the same window is left to the engine`() {
        assertEquals(null, navigation.onLoadRequest(session, request(SIGN_IN, SAME_WINDOW)))
        assertEquals(emptyList<GeckoSession.Loader>(), session.loaded)
        assertEquals(emptyList<String>(), inBrowser)
    }

    @Test
    fun `a link to another site goes to the browser and the page stays`() {
        leaves(request(ELSEWHERE, SAME_WINDOW), ELSEWHERE)
    }

    @Test
    fun `a link to another site in a new window goes to the browser, without a window`() {
        leaves(request(ELSEWHERE, NEW_WINDOW), ELSEWHERE)
    }

    @Test
    fun `a server redirect to another site goes to the browser and the load is stopped`() {
        leaves(request(ELSEWHERE, SAME_WINDOW, IS_REDIRECT), ELSEWHERE)

        assertEquals(1, session.stops)
    }

    @Test
    fun `a refused link leaves the page loading`() {
        leaves(request(ELSEWHERE, SAME_WINDOW), ELSEWHERE)

        assertEquals(0, session.stops)
    }

    @Test
    fun `the redirect page of YouTube is skipped, in this window or a new one`() {
        val redirect = "https://www.youtube.com/redirect?q=https%3A%2F%2Fexample.org%2Fa"

        leaves(request(redirect, SAME_WINDOW), "https://example.org/a")
        leaves(request(redirect, NEW_WINDOW), "https://example.org/a")
    }

    @Test
    fun `what a frame loads from another site never opens the browser`() {
        assertEquals(
            null,
            navigation.onSubframeLoadRequest(session, request(ELSEWHERE, SAME_WINDOW))
        )
        assertEquals(emptyList<String>(), inBrowser)
    }

    @Test
    fun `an address that is not a web one stays with the engine`() {
        listOf("about:blank", "mailto:a@example.org", "intent://example.org/#Intent;end").forEach {
            assertEquals(it, null, navigation.onLoadRequest(session, request(it, SAME_WINDOW)))
        }
        assertEquals(emptyList<String>(), inBrowser)
    }

    private fun leaves(request: LoadRequest, target: String) {
        inBrowser.clear()

        val answer = navigation.onLoadRequest(session, request)

        assertEquals(AllowOrDeny.DENY, answer?.poll(0))
        assertEquals(listOf(target), inBrowser)
        assertEquals(emptyList<GeckoSession.Loader>(), session.loaded)
    }

    /**
     * GeckoView only builds a request itself. [window] and [flags] are Gecko's numbers, not the
     * Java ones.
     */
    private fun request(address: String, window: Int, flags: Int = 0): LoadRequest {
        val constructor = LoadRequest::class.java.getDeclaredConstructor(
            String::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        constructor.isAccessible = true
        return constructor.newInstance(address, null, window, flags, false, false)
    }

    private class RecordingSession : GeckoSession() {
        val loaded = mutableListOf<Loader>()
        var stops = 0
            private set

        override fun load(request: Loader) {
            loaded += request
        }

        override fun stop() {
            stops++
        }
    }

    private companion object {
        const val SIGN_IN = "https://accounts.google.com/"
        const val ELSEWHERE = "https://example.org/page"

        // nsIBrowserDOMWindow.OPEN_CURRENTWINDOW and OPEN_NEWWINDOW.
        const val SAME_WINDOW = 1
        const val NEW_WINDOW = 2

        // nsIWebNavigation.LOAD_FLAGS_IS_REDIRECT.
        const val IS_REDIRECT = 0x800000
    }
}
