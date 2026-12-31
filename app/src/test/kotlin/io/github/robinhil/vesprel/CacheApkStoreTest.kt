package io.github.robinhil.vesprel

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Looper
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSigningInfo

private const val BODY = "the bytes of an APK"
private const val APK_URL = "https://example.org/vesprel-1.4.0.apk"
private const val SHA256_URL = "$APK_URL.sha256"
private const val INSTALLED_CODE = 5L
private const val KEY = "0a"

/** The server and what Android reads in the APK are made up; the cache is Robolectric's. */
@RunWith(RobolectricTestRunner::class)
class CacheApkStoreTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    private val answers = mutableMapOf(
        SHA256_URL to FakeConnection(200, "${sha256(BODY)}  vesprel-1.4.0.apk\n"),
        APK_URL to FakeConnection(200, BODY)
    )

    private var archive: PackageInfo? = null

    @Before
    fun setUp() {
        val installed = shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName)
        installed.longVersionCode = INSTALLED_CODE
        installed.signingInfo = signedBy(KEY)
        archive = packageInfo()
    }

    @Test
    fun `a file that passes every check is kept in the cache`() {
        val apk = checkNotNull(fetch())

        assertEquals(BODY, apk.readText())
        assertEquals(listOf(apk), cachedFiles())
        assertEquals("Vesprel", answers.getValue(APK_URL).getRequestProperty("User-Agent"))
        answers.values.forEach { assertEquals(true, it.disconnected) }
    }

    @Test
    fun `a wrong hash is refused`() {
        publish("${sha256("other bytes")}  vesprel-1.4.0.apk")

        assertRefused()
    }

    @Test
    fun `an incomplete file is refused`() {
        answers[APK_URL] = FakeConnection(200, BODY.dropLast(1))

        assertRefused()
    }

    @Test
    fun `a published file without a lowercase hash first is refused`() {
        listOf(
            "",
            "\n",
            "vesprel-1.4.0.apk  ${sha256(BODY)}",
            sha256(BODY).uppercase(),
            "<html>${sha256(BODY)}</html>",
            " ".repeat(1000) + sha256(BODY)
        ).forEach {
            publish(it)

            assertRefused()
        }
    }

    @Test
    fun `another package is refused`() {
        archive = packageInfo(name = "org.example.other")

        assertRefused()
    }

    @Test
    fun `a version code that is not higher is refused`() {
        listOf(INSTALLED_CODE, INSTALLED_CODE - 1).forEach {
            archive = packageInfo(versionCode = it)

            assertRefused()
        }
    }

    @Test
    fun `another signing certificate is refused`() {
        listOf(signedBy("0b"), signedBy(KEY, "0b"), signedBy(), null).forEach {
            archive = packageInfo(signingInfo = it)

            assertRefused()
        }
    }

    @Test
    fun `an installed app without a certificate accepts nothing`() {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).signingInfo =
            null
        archive = packageInfo(signingInfo = null)

        assertRefused()
    }

    @Test
    fun `a file Android cannot read is refused`() {
        archive = null

        assertRefused()
    }

    /** With the reader of the app: these bytes are no APK. */
    @Test
    fun `Android's own reader refuses a file that is no APK`() {
        assertNull(answer(CacheApkStore(app, connect = answers::getValue)))
        assertEquals(emptyList<File>(), cachedFiles())
    }

    @Test
    fun `an error status is refused`() {
        listOf(SHA256_URL, APK_URL).forEach { url ->
            val good = answers.getValue(url)
            answers[url] = FakeConnection(404, BODY)

            assertRefused()
            answers[url] = good
        }
    }

    @Test
    fun `a connection cut in the middle of the file is refused`() {
        answers[APK_URL] = FakeConnection(200, BODY.take(5), IOException("cut"))

        assertRefused()
    }

    @Test
    fun `an address that cannot be opened is refused`() {
        answers.remove(APK_URL)

        assertRefused()
    }

    @Test
    fun `clearing deletes the file of an earlier launch`() {
        assertNotNull(fetch())

        store().clear()

        assertEquals(emptyList<File>(), cachedFiles())
    }

    private fun assertRefused() {
        assertNull(fetch())
        assertFalse(cachedFiles().isNotEmpty())
    }

    private fun publish(content: String) {
        answers[SHA256_URL] = FakeConnection(200, content)
    }

    private fun store() = CacheApkStore(app, { archive }, answers::getValue)

    private fun fetch() = answer(store())

    /** Asks and waits for the answer, which comes from another thread to the main one. */
    private fun answer(store: ApkStore): File? {
        val told = mutableListOf<File?>()

        store.fetch(Release("1.4.0", APK_URL, SHA256_URL)) { told += it }

        val deadline = System.nanoTime() + 5_000_000_000
        while (told.isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        return told.single()
    }

    private fun cachedFiles() = app.cacheDir.walk().filter { it.isFile }.toList()

    private fun packageInfo(
        name: String = app.packageName,
        versionCode: Long = INSTALLED_CODE + 1,
        signingInfo: SigningInfo? = signedBy(KEY)
    ) = PackageInfo().also {
        it.packageName = name
        it.longVersionCode = versionCode
        it.signingInfo = signingInfo
    }

    // Robolectric replaces the signers of a SigningInfo with those given to its shadow.
    private fun signedBy(vararg certificates: String) = SigningInfo().also { info ->
        Shadow.extract<ShadowSigningInfo>(info)
            .setSignatures(certificates.map(::Signature).toTypedArray())
    }

    private fun sha256(text: String) =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).toHexString()
}
