package io.github.robinhil.vesprel

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlin.concurrent.thread

private const val LATEST_RELEASE =
    "https://api.github.com/repos/RobinHil/vesprel/releases/latest"
private const val TIMEOUT_MILLIS = 10_000
private const val TAG = "Vesprel"

/** Where the latest published release is read. */
fun interface ReleaseFeed {
    /** Answers its description, later and on the main thread, or null when it cannot be read. */
    fun latest(answer: (String?) -> Unit)
}

/** GitHub's public API, asked without a token. */
class GitHubFeed(
    private val connect: () -> HttpURLConnection = { openConnection(LATEST_RELEASE) }
) : ReleaseFeed {
    override fun latest(answer: (String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread(name = "release-check") {
            val body = read()
            main.post { answer(body) }
        }
    }

    // Anything thrown on this thread would take the app down: a check must never do that.
    private fun read(): String? = try {
        val connection = connect()
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.readBody { it.readBytes().decodeToString() }
    } catch (error: Exception) {
        Log.w(TAG, "No release read", error)
        null
    }
}

internal fun openConnection(url: String) = URI(url).toURL().openConnection() as HttpURLConnection

/** Reads the body of a successful answer, then closes the connection. Anything else throws. */
internal fun <T> HttpURLConnection.readBody(read: (InputStream) -> T): T = try {
    connectTimeout = TIMEOUT_MILLIS
    readTimeout = TIMEOUT_MILLIS
    // Android's own value would tell GitHub the model and build of the phone.
    setRequestProperty("User-Agent", "Vesprel")
    val status = responseCode
    if (status != HttpURLConnection.HTTP_OK) throw IOException("GitHub answered $status")
    inputStream.use(read)
} finally {
    disconnect()
}
