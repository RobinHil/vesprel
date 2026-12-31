package io.github.robinhil.vesprel

import android.os.Looper
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** No request leaves the machine: the connection is a fake. */
@RunWith(RobolectricTestRunner::class)
class GitHubFeedTest {
    @Test
    fun `the body of an answer is read, without a token`() {
        val connection = FakeConnection(200, "{}")

        assertEquals("{}", ask { connection })
        assertNull(connection.getRequestProperty("Authorization"))
        assertEquals("Vesprel", connection.getRequestProperty("User-Agent"))
        assertTrue(connection.disconnected)
    }

    @Test
    fun `the caller does not wait for GitHub`() {
        val returned = CountDownLatch(1)
        var returnedFirst = false

        ask(afterCall = returned::countDown) {
            returnedFirst = returned.await(5, TimeUnit.SECONDS)
            FakeConnection(200, "{}")
        }

        assertTrue(returnedFirst)
    }

    @Test
    fun `an error status answers nothing`() {
        // No release yet, limit reached, server failure.
        listOf(404, 403, 429, 500).forEach { status ->
            assertNull(ask { FakeConnection(status, """{"message": "no"}""") })
        }
    }

    @Test
    fun `no network answers nothing`() {
        assertNull(ask { throw UnknownHostException() })
        assertNull(ask { FakeConnection(200, failure = IOException("cut")) })
    }

    /** Asks and waits for the answer, which comes from another thread to the main one. */
    private fun ask(afterCall: () -> Unit = {}, connect: () -> HttpURLConnection): String? {
        val answers = mutableListOf<String?>()

        GitHubFeed(connect).latest { answers += it }
        afterCall()

        val deadline = System.nanoTime() + 5_000_000_000
        while (answers.isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        return answers.single()
    }

    private class FakeConnection(
        private val status: Int,
        private val body: String = "",
        private val failure: IOException? = null
    ) : HttpURLConnection(URI("https://example.org").toURL()) {
        var disconnected = false
            private set

        override fun getResponseCode() = status

        override fun getInputStream(): InputStream =
            failure?.let { throw it } ?: ByteArrayInputStream(body.toByteArray())

        override fun connect() = Unit

        override fun disconnect() {
            disconnected = true
        }

        override fun usingProxy() = false
    }
}
