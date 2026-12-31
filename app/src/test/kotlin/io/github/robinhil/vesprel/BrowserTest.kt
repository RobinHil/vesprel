package io.github.robinhil.vesprel

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BrowserTest {
    private val application = RuntimeEnvironment.getApplication()

    @Test
    fun `an address is shown by a plain view intent, for any browser`() {
        application.openInBrowser("HTTPS://example.org/a?b=c#d")

        val intent = checkNotNull(shadowOf(application).nextStartedActivity)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(Uri.parse("https://example.org/a?b=c#d"), intent.data)
        assertEquals(setOf(Intent.CATEGORY_BROWSABLE), intent.categories)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags)
        assertNull(intent.component)
        assertNull(intent.`package`)
        assertNull(intent.extras)
    }

    @Test
    fun `a phone without a browser does not crash the app`() {
        shadowOf(application).checkActivities(true)

        application.openInBrowser("https://example.org/")

        assertNull(shadowOf(application).nextStartedActivity)
    }
}
