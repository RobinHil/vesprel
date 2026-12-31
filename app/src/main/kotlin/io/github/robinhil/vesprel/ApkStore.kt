package io.github.robinhil.vesprel

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File
import java.net.HttpURLConnection
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.concurrent.thread

private const val TAG = "Vesprel"

// Far more than a hash and a file name take, and little enough to hold in memory.
private const val SHA256_FILE_BYTES = 256

private val WHITESPACE = Regex("""\s+""")

private val SIGNERS = PackageManager.PackageInfoFlags.of(
    PackageManager.GET_SIGNING_CERTIFICATES.toLong()
)

/** Where the APK of a release is downloaded. */
interface ApkStore {
    /** Deletes what an earlier launch left, such as an interrupted download. */
    fun clear()

    /**
     * Downloads the APK of [release] and checks it (SPEC 5.4). Answers, later and on the main
     * thread, the file that passed every check, or null, with no file left.
     */
    fun fetch(release: Release, answer: (File?) -> Unit)
}

/** Keeps the APK in the cache of the app. [archive] reads what an APK file says of itself. */
class CacheApkStore(
    private val context: Context,
    private val archive: (File) -> PackageInfo? = {
        context.packageManager.getPackageArchiveInfo(it.path, SIGNERS)
    },
    private val connect: (String) -> HttpURLConnection = ::openConnection
) : ApkStore {
    private val directory = File(context.cacheDir, "update")

    override fun clear() {
        directory.deleteRecursively()
    }

    override fun fetch(release: Release, answer: (File?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread(name = "update-download") {
            val apk = verified(release)
            main.post { answer(apk) }
        }
    }

    // Whatever goes wrong, the answer is the same: no update, and no file.
    private fun verified(release: Release): File? {
        val apk = File(directory, "vesprel.apk")
        return try {
            val published = publishedHash(release.sha256Url)
            directory.mkdirs()
            check(download(release.apkUrl, apk) == published) { "Not the published SHA-256" }
            checkReplacesInstalledApp(apk)
            apk
        } catch (error: Exception) {
            Log.w(TAG, "Update refused", error)
            apk.delete()
            null
        }
    }

    /** The first field of the published file. */
    private fun publishedHash(url: String): String = connect(url).readBody {
        it.readNBytes(SHA256_FILE_BYTES).decodeToString().trim().split(WHITESPACE).first()
    }

    /** Writes the file at [url] to [apk] and answers its SHA-256, in lowercase hexadecimal. */
    private fun download(url: String, apk: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        connect(url).readBody { body ->
            apk.outputStream().use { DigestInputStream(body, digest).copyTo(it) }
        }
        return digest.digest().toHexString()
    }

    private fun checkReplacesInstalledApp(apk: File) {
        val installed = context.packageManager.getPackageInfo(context.packageName, SIGNERS)
        val update = checkNotNull(archive(apk)) { "Not a readable APK" }
        check(update.packageName == installed.packageName) { "Another package" }
        check(update.longVersionCode > installed.longVersionCode) { "Not a higher version code" }
        val certificates = installed.certificates()
        check(certificates.isNotEmpty() && update.certificates() == certificates) {
            "Another signing certificate"
        }
    }

    private fun PackageInfo.certificates() = signingInfo?.apkContentsSigners.orEmpty().toSet()
}
