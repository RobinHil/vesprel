package io.github.robinhil.vesprel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric gives Android's JSON reader, which a plain JVM test lacks. */
@RunWith(RobolectricTestRunner::class)
class UpdaterTest {
    @Test
    fun `a newer release is read with its two files`() {
        assertEquals(
            Release(
                version = "1.4.0",
                apkUrl = "https://example.org/vesprel-1.4.0.apk",
                sha256Url = "https://example.org/vesprel-1.4.0.apk.sha256"
            ),
            newerRelease(releaseJson("v1.4.0"), "1.3.0")
        )
    }

    @Test
    fun `the installed version and older ones are no update`() {
        assertNull(newerRelease(releaseJson("v1.3.0"), "1.3.0"))
        assertNull(newerRelease(releaseJson("v1.2.9"), "1.3.0"))
        assertNull(newerRelease(releaseJson("v0.9.0"), "1.3.0"))
    }

    @Test
    fun `versions are compared as numbers`() {
        assertEquals("0.10.0", newerRelease(releaseJson("v0.10.0"), "0.9.0")?.version)
        assertNull(newerRelease(releaseJson("v0.9.0"), "0.10.0"))
        assertEquals("1.0.10", newerRelease(releaseJson("v1.0.10"), "1.0.9")?.version)
        assertEquals("10.0.0", newerRelease(releaseJson("v10.0.0"), "9.9.9")?.version)
    }

    @Test
    fun `a release without its APK or its SHA-256 file is no update`() {
        val (apk, sha256) = releaseFiles("1.4.0")

        assertNull(newerRelease(releaseJson("v1.4.0", listOf(apk)), "1.3.0"))
        assertNull(newerRelease(releaseJson("v1.4.0", listOf(sha256)), "1.3.0"))
        assertNull(newerRelease(releaseJson("v1.4.0", emptyList()), "1.3.0"))
        assertNull(newerRelease(releaseJson("v1.4.0", releaseFiles("1.3.0")), "1.3.0"))
    }

    @Test
    fun `a tag that is not a version is no update`() {
        listOf("1.4.0", "v1.4", "v1.4.0-rc1", "vnext", "v99999999999.0.0").forEach {
            assertNull(it, newerRelease(releaseJson(it), "1.3.0"))
        }
    }

    @Test
    fun `an unreadable answer is no update`() {
        listOf(
            "",
            "<html></html>",
            "[]",
            """{"message": "Not Found"}""",
            """{"tag_name": "v1.4.0"}""",
            """{"tag_name": "v1.4.0", "assets": [{}]}"""
        ).forEach {
            assertNull(it, newerRelease(it, "1.3.0"))
        }
    }

    @Test
    fun `the observer is told when the check answers`() {
        val feed = FakeFeed()
        val told = mutableListOf<String?>()
        val updater = Updater(feed, "1.3.0")

        updater.observe { told += it?.version }
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf(null, "1.4.0"), told)
        assertEquals(1, feed.requests)
    }

    @Test
    fun `an observer that left is told nothing`() {
        val feed = FakeFeed()
        val told = mutableListOf<Release?>()
        val updater = Updater(feed, "1.3.0")

        val observer: (Release?) -> Unit = { told += it }
        updater.observe(observer)
        updater.stopObserving(observer)
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf<Release?>(null), told)
    }
}
