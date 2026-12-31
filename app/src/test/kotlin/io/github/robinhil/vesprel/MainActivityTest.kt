package io.github.robinhil.vesprel

import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @Test
    fun `the launch screen shows the logo`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val logo = controller.setup().get().findViewById<View>(R.id.logo)

            assertTrue(logo.isShown)
            assertEquals("Vesprel", logo.contentDescription)
        }
    }
}
