package io.github.robinhil.vesprel

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val APK = File("vesprel.apk")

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
        val updater = Updater(feed, "1.3.0", FakeApks(), FakeInstaller())

        updater.observe { told += it }
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf(UpdateState.None, UpdateState.Available(release())), told)
        assertEquals(1, feed.requests)
    }

    @Test
    fun `an observer that left is told nothing`() {
        val feed = FakeFeed()
        val told = mutableListOf<UpdateState>()
        val updater = Updater(feed, "1.3.0", FakeApks(), FakeInstaller())

        val observer: (UpdateState) -> Unit = { told += it }
        updater.observe(observer)
        updater.stopObserving(observer)
        feed.answer(releaseJson("v1.4.0"))

        assertEquals(listOf<UpdateState>(UpdateState.None), told)
    }

    @Test
    fun `a launch deletes what an earlier one left`() {
        val apks = FakeApks()

        Updater(FakeFeed(), "1.3.0", apks, FakeInstaller())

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
        val updater = Updater(FakeFeed(), "1.3.0", apks, FakeInstaller())

        updater.download()

        assertEquals(emptyList<Release>(), apks.fetched)
    }

    @Test
    fun `a ready file is handed to Android at once when the app is on screen`() {
        val installer = FakeInstaller()
        val apks = FakeApks()
        val (updater) = updaterWithRelease(apks, installer)
        updater.screenShown()

        updater.download()
        apks.end(APK)

        assertEquals(listOf(APK), installer.installations.map { it.apk })
    }

    @Test
    fun `a download that ends in the background is installed once the app is back`() {
        val installer = FakeInstaller()
        val apks = FakeApks()
        val (updater) = updaterWithRelease(apks, installer)
        updater.screenShown()
        updater.download()
        updater.screenHidden()

        apks.end(APK)
        assertEquals(0, installer.installations.size)

        updater.screenShown()
        assertEquals(1, installer.installations.size)
    }

    @Test
    fun `an app left before Android is asked to confirm is asked again once back`() {
        val apks = FakeApks()
        val (updater, installer, told) = installing(apks)
        val before = apks.clears
        updater.screenHidden()

        installer.installations.single().commit()
        updater.leaveInstall()

        assertEquals(before, apks.clears)
        assertEquals(UpdateState.Installing(release(), APK), told.last())

        updater.screenShown()

        assertEquals(listOf(APK, APK), installer.installations.map { it.apk })
        installer.installations.first().end(InstallResult.DECLINED)
        assertEquals(UpdateState.Installing(release(), APK), told.last())
    }

    @Test
    fun `an installation is asked once, whatever the screens do meanwhile`() {
        val (updater, installer) = installing()

        updater.screenShown()
        updater.screenHidden()
        updater.screenHidden()
        updater.screenShown()

        assertEquals(1, installer.installations.size)
    }

    @Test
    fun `the file is deleted once Android holds its copy`() {
        val apks = FakeApks()
        val (_, installer, told) = installing(apks)
        val before = apks.clears

        installer.installations.single().commit()

        assertEquals(before + 1, apks.clears)
        assertEquals(UpdateState.Installing(release(), APK), told.last())
    }

    @Test
    fun `each end of an installation deletes the file and says where the update stands`() {
        mapOf(
            InstallResult.INSTALLED to UpdateState.None,
            InstallResult.DECLINED to UpdateState.Available(release()),
            InstallResult.FAILED to UpdateState.Failed
        ).forEach { (result, state) ->
            val apks = FakeApks()
            val (_, installer, told) = installing(apks)
            val before = apks.clears

            installer.installations.single().end(result)

            assertEquals(state, told.last())
            assertEquals(before + 1, apks.clears)
        }
    }

    @Test
    fun `a declined update can be asked again`() {
        val apks = FakeApks()
        val (updater, installer) = installing(apks)
        installer.installations.single().end(InstallResult.DECLINED)

        updater.download()
        apks.end(APK)

        assertEquals(2, apks.fetched.size)
        assertEquals(2, installer.installations.size)
    }

    @Test
    fun `a confirmation removed from the screen counts as declined`() {
        val (updater, installer, told) = installing()
        installer.installations.single().commit()

        updater.leaveInstall()

        assertEquals(UpdateState.Available(release()), told.last())
    }

    @Test
    fun `before Android is asked to confirm there is nothing to leave`() {
        val (updater, _, told) = installing()

        updater.leaveInstall()

        assertEquals(UpdateState.Installing(release(), APK), told.last())
    }

    @Test
    fun `an installation that was left changes nothing anymore`() {
        val apks = FakeApks()
        val (updater, installer, told) = installing(apks)
        val left = installer.installations.single()
        left.commit()
        updater.leaveInstall()
        updater.download()
        val before = apks.clears

        left.commit()
        left.end(InstallResult.FAILED)

        assertEquals(UpdateState.Downloading, told.last())
        assertEquals(before, apks.clears)
    }

    private data class Installation(
        val updater: Updater,
        val installer: FakeInstaller,
        val told: List<UpdateState>
    )

    /** An update on screen, downloaded and handed to Android. */
    private fun installing(apks: FakeApks = FakeApks()): Installation {
        val installer = FakeInstaller()
        val (updater, told) = updaterWithRelease(apks, installer)
        updater.screenShown()
        updater.download()
        apks.end(APK)
        return Installation(updater, installer, told)
    }

    private fun updaterWithRelease(
        apks: FakeApks,
        installer: FakeInstaller = FakeInstaller()
    ): Pair<Updater, List<UpdateState>> {
        val feed = FakeFeed()
        val updater = Updater(feed, "1.3.0", apks, installer)
        feed.answer(releaseJson("v1.4.0"))
        val told = mutableListOf<UpdateState>()
        updater.observe { told += it }
        return updater to told
    }

    private fun release() = checkNotNull(newerRelease(releaseJson("v1.4.0"), "1.3.0"))
}
