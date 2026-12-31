package io.github.robinhil.vesprel

import java.io.File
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
        val told = mutableListOf<UpdateState>()
        val updater = Updater(feed, "1.3.0", FakeApks())

        updater.observe { told += it }
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf(UpdateState.None, UpdateState.Available(release())), told)
        assertEquals(1, feed.requests)
    }

    @Test
    fun `an observer that left is told nothing`() {
        val feed = FakeFeed()
        val told = mutableListOf<UpdateState>()
        val updater = Updater(feed, "1.3.0", FakeApks())

        val observer: (UpdateState) -> Unit = { told += it }
        updater.observe(observer)
        updater.stopObserving(observer)
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf<UpdateState>(UpdateState.None), told)
    }

    @Test
    fun `a launch deletes what an earlier one left`() {
        val apks = FakeApks()

        Updater(FakeFeed(), "1.3.0", apks)

        assertEquals(1, apks.clears)
    }

    @Test
    fun `the available release is downloaded once, then ready to be installed`() {
        val apks = FakeApks()
        val (updater, told) = updaterWithRelease(apks)

        updater.download()
        updater.download()
        apks.end(File("vesprel.apk"))
        updater.download()

        assertEquals(listOf(release()), apks.fetched)
        assertEquals(
            listOf(
                UpdateState.Available(release()),
                UpdateState.Downloading,
                UpdateState.Installing(release(), File("vesprel.apk"))
            ),
            told
        )
    }

    @Test
    fun `a download that gives no file is a failed update`() {
        val apks = FakeApks()
        val (updater, told) = updaterWithRelease(apks)

        updater.download()
        apks.end(null)

        assertEquals(UpdateState.Failed, told.last())
    }

    @Test
    fun `without a newer release nothing is downloaded`() {
        val apks = FakeApks()
        val updater = Updater(FakeFeed(), "1.3.0", apks)

        updater.download()

        assertEquals(emptyList<Release>(), apks.fetched)
    }

    private fun updaterWithRelease(apks: FakeApks): Pair<Updater, List<UpdateState>> {
        val feed = FakeFeed()
        val updater = Updater(feed, "1.3.0", apks)
        feed.answer(releaseJson("v1.4.0"))
        val told = mutableListOf<UpdateState>()
        updater.observe { told += it }
        return updater to told
    }

    private fun release() = checkNotNull(newerRelease(releaseJson("v1.4.0"), "1.3.0"))
}
