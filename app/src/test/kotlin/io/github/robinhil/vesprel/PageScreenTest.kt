package io.github.robinhil.vesprel

import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoSession
import org.robolectric.RobolectricTestRunner

/** What the engine keeps of what a page asks of the screen. The session is never opened. */
@RunWith(RobolectricTestRunner::class)
class PageScreenTest {
    private val session = GeckoSession()
    private val screen = PageScreen()

    @Test
    fun `a page that goes full screen and back is told so`() {
        screen.onFullScreen(session, true)
        assertEquals(ScreenRequest(fullScreen = true), screen.request.value)

        screen.onFullScreen(session, false)
        assertEquals(ScreenRequest(), screen.request.value)
    }

    @Test
    fun `the orientation asked in full screen is allowed and kept`() {
        screen.onFullScreen(session, true)

        val answer = screen.onOrientationLock(SCREEN_ORIENTATION_SENSOR_LANDSCAPE)

        assertEquals(AllowOrDeny.ALLOW, answer.poll(0))
        assertEquals(
            ScreenRequest(true, SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
            screen.request.value
        )
        screen.onOrientationUnlock()
        assertEquals(ScreenRequest(fullScreen = true), screen.request.value)
    }

    @Test
    fun `the next full screen does not inherit the orientation of the previous one`() {
        screen.onFullScreen(session, true)
        screen.onOrientationLock(SCREEN_ORIENTATION_SENSOR_LANDSCAPE)

        screen.onFullScreen(session, false)
        screen.onFullScreen(session, true)

        assertEquals(ScreenRequest(fullScreen = true), screen.request.value)
    }
}
