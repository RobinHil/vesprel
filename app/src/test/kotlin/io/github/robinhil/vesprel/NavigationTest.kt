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

    @Test
    fun `a link to a new window is loaded here, on behalf of the page and not of the user`() {
        val answer = Navigation().onLoadRequest(session, request(NEW_WINDOW))

        assertEquals(AllowOrDeny.DENY, answer?.poll(0))
        assertEquals(
            listOf(GeckoSession.Loader().uri(ADDRESS).referrer(session)),
            session.loaded
        )
    }

    @Test
    fun `a link to the same window is left to the engine`() {
        assertEquals(null, Navigation().onLoadRequest(session, request(SAME_WINDOW)))
        assertEquals(emptyList<GeckoSession.Loader>(), session.loaded)
    }

    /** GeckoView only builds a request itself. [window] is Gecko's number, not the Java one. */
    private fun request(window: Int): LoadRequest {
        val constructor = LoadRequest::class.java.getDeclaredConstructor(
            String::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        constructor.isAccessible = true
        return constructor.newInstance(ADDRESS, null, window, 0, false, false)
    }

    private class RecordingSession : GeckoSession() {
        val loaded = mutableListOf<Loader>()

        override fun load(request: Loader) {
            loaded += request
        }
    }

    private companion object {
        const val ADDRESS = "https://accounts.google.com/"

        // nsIBrowserDOMWindow.OPEN_CURRENTWINDOW and OPEN_NEWWINDOW.
        const val SAME_WINDOW = 1
        const val NEW_WINDOW = 2
    }
}
