package io.github.robinhil.vesprel

import org.junit.Assert.assertEquals
import org.junit.Test

class LinksTest {
    @Test
    fun `each host of YouTube is accepted as it is over https`() {
        listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be").forEach { host ->
            val address = "https://$host/dQw4w9WgXcQ"

            assertEquals(address, youtubeAddress(address))
        }
    }

    @Test
    fun `an http link is loaded over https`() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            youtubeAddress("http://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )
        assertEquals("https://youtu.be/abc", youtubeAddress("http://youtu.be:80/abc"))
    }

    @Test
    fun `the path, the query and the fragment are kept as they are`() {
        listOf(
            "https://m.youtube.com",
            "https://m.youtube.com/",
            "https://youtu.be/abc?si=x%26y&t=42",
            "https://www.youtube.com/results?search_query=a+b%20c#top",
            "https://www.youtube.com/@name/videos",
            "https://youtu.be/redirect"
        ).forEach { assertEquals(it, youtubeAddress(it)) }
    }

    @Test
    fun `the scheme, the host and the usual port are written one way`() {
        assertEquals("https://youtu.be/AbC", youtubeAddress("HTTPS://YouTu.BE/AbC"))
        assertEquals("https://youtube.com/", youtubeAddress("https://youtube.com:443/"))
    }

    @Test
    fun `other hosts are refused, the ones that look like YouTube included`() {
        refused(
            "https://example.org/",
            "https://accounts.google.com/",
            "https://music.youtube.com/",
            "https://www.youtu.be/abc",
            "https://youtube.co/",
            "https://evilyoutube.com/",
            "https://youtube.com.example.org/",
            "https://youtube.com./",
            "https://youtube-com.example.org/",
            // A Cyrillic letter in place of the first o.
            "https://y\u043Eutube.com/",
            "https://%79outube.com/",
            "https://127.0.0.1/",
            "https://[::1]/",
            "https://example.org/https://youtube.com/",
            "https://example.org?u=https://youtube.com/",
            "https://example.org#@youtube.com"
        )
    }

    @Test
    fun `the redirect page of YouTube is refused, it leads to other sites`() {
        refused(
            "https://www.youtube.com/redirect?q=https%3A%2F%2Fexample.org%2F",
            "http://youtube.com/redirect?q=https%3A%2F%2Fexample.org%2F",
            "https://m.youtube.com/redirect/?q=https%3A%2F%2Fexample.org%2F",
            "https://youtube.com//redirect",
            "https://youtube.com/%72edirect?q=https%3A%2F%2Fexample.org%2F",
            "https://youtube.com/./redirect?q=https%3A%2F%2Fexample.org%2F",
            "https://youtube.com/a/../redirect?q=https%3A%2F%2Fexample.org%2F",
            "https://youtube.com/%2E/redirect?q=https%3A%2F%2Fexample.org%2F",
            "https://youtube.com/a/%2e%2E/redirect?q=https%3A%2F%2Fexample.org%2F"
        )
    }

    @Test
    fun `a user name in the address is refused`() {
        refused(
            "https://youtube.com@example.org/",
            "https://example.org@youtube.com/",
            "https://user:password@www.youtube.com/",
            "https://@youtube.com/",
            "https://youtube.com%2F@example.org/",
            "https://youtube.com@example.org@youtube.com/"
        )
    }

    @Test
    fun `an unusual port is refused`() {
        refused(
            "https://youtube.com:8443/",
            "https://youtube.com:80/",
            "http://youtube.com:443/",
            "https://youtube.com:-1/",
            "https://youtube.com:99999999999/"
        )
    }

    @Test
    fun `other schemes are refused`() {
        refused(
            "ftp://youtube.com/",
            "ws://youtube.com/",
            "file://youtube.com/etc/hosts",
            "content://youtube.com/1",
            "javascript://youtube.com/%0Aalert(1)",
            "javascript:alert(1)",
            "data:text/html,youtube.com",
            "intent://youtube.com/#Intent;scheme=https;end",
            "vnd.youtube:dQw4w9WgXcQ",
            "resource://youtube.com/",
            "moz-extension://youtube.com/",
            "view-source:https://youtube.com/",
            "about:config"
        )
    }

    @Test
    fun `a malformed address is refused`() {
        refused(
            "",
            "youtube.com",
            "//youtube.com/",
            "/watch?v=abc",
            "https:youtube.com",
            "https:/youtube.com",
            "https:///youtube.com",
            "https://",
            "https://youtube.com\\@example.org/",
            "https://example.org\\@youtube.com/",
            "https:\\\\youtube.com",
            " https://youtube.com/",
            "https://youtube.com/ ",
            "https://youtube.com/a b",
            "https://you\ttube.com/",
            "https://youtube.com/\nhttps://example.org/",
            "https://youtube.com/\u0000",
            "https://youtube.com/%zz"
        )
    }

    private fun refused(vararg addresses: String) =
        addresses.forEach { assertEquals(it, null, youtubeAddress(it)) }
}
