package io.github.robinhil.vesprel

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser

private const val ANDROID = "http://schemas.android.com/apk/res/android"

@RunWith(RobolectricTestRunner::class)
class DebugBuildTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestApp

    @Test
    fun `the text extra blocker_url gives the package to install`() {
        val intent = Intent(app, MainActivity::class.java)
            .putExtra("blocker_url", "https://example.org/older.xpi")

        Robolectric.buildActivity(MainActivity::class.java, intent).use {
            it.setup()
            app.engine.answerSearch(null)

            assertEquals(listOf("https://example.org/older.xpi"), app.engine.installations)
        }
    }

    @Test
    fun `the shortcut opens the settings of this build, above the page`() {
        val xml = app.resources.getXml(R.xml.shortcuts)
        val targets = mutableListOf<Pair<String, String>>()
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType == XmlPullParser.START_TAG && xml.name == "intent") {
                targets += xml.getAttributeValue(ANDROID, "targetPackage") to
                    xml.getAttributeValue(ANDROID, "targetClass")
            }
        }

        assertEquals(
            listOf(
                app.packageName to MainActivity::class.java.name,
                app.packageName to SettingsActivity::class.java.name
            ),
            targets
        )
    }
}
