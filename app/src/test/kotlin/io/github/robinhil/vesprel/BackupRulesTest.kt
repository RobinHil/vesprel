package io.github.robinhil.vesprel

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser

/**
 * Android excludes a domain only when it is named: excluding `root` leaves out `files/`, where the
 * engine keeps the signed-in session.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {
    @Test
    fun `neither a cloud backup nor a transfer to another phone takes any app data`() {
        val domains = listOf("root", "file", "database", "sharedpref", "external")
        val deviceProtected =
            listOf("device_root", "device_file", "device_database", "device_sharedpref")
        val every = (domains + deviceProtected).toSet()

        assertEquals(mapOf("cloud-backup" to every, "device-transfer" to every), excluded())
    }

    /** The domains excluded whole, by section of the rules. */
    private fun excluded(): Map<String, Set<String>> {
        val rules = RuntimeEnvironment.getApplication().resources
            .getXml(R.xml.data_extraction_rules)
        val excluded = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        while (rules.next() != XmlPullParser.END_DOCUMENT) {
            if (rules.eventType != XmlPullParser.START_TAG) continue
            when (rules.name) {
                "cloud-backup", "device-transfer" -> section = rules.name

                "exclude" -> if (rules.getAttributeValue(null, "path") == null) {
                    excluded.getOrPut(section) { mutableSetOf() }
                        .add(rules.getAttributeValue(null, "domain"))
                }
            }
        }
        return excluded
    }
}
