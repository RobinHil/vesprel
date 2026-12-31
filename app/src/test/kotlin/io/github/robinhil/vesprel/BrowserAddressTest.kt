package io.github.robinhil.vesprel

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which pages Vesprel shows and which go to the phone's browser (D020). */
@RunWith(RobolectricTestRunner::class)
class BrowserAddressTest {
    @Test
    fun `the pages of YouTube stay`() {
        stay(
            "https://m.youtube.com/",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/logout",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://m.youtube.com/signin?action_handle_signin=true&next=%2F",
            "https://accounts.youtube.com/accounts/SetSID?ssdc=1",
            "https://consent.youtube.com/ml?continue=https://m.youtube.com/&gl=FR",
            "HTTPS://M.YouTube.COM:443/",
            "http://www.youtube.com:80/"
        )
    }

    @Test
    fun `signing in, out or changing account at Google stays`() {
        stay(
            "https://accounts.google.com/ServiceLogin?service=youtube",
            "https://accounts.google.com/v3/signin/identifier?flowName=GlifWebSignIn",
            "https://accounts.google.com/v3/signin/challenge/pk",
            "https://accounts.google.com/v3/signin/challenge/totp",
            "https://accounts.google.com/signin/recovery",
            "https://accounts.google.com/AccountChooser",
            "https://accounts.google.com/AddSession",
            "https://accounts.google.com/Logout?continue=https://m.youtube.com/",
            "https://myaccount.google.com/signinoptions/passkeys",
            "https://gds.google.com/web/recoveryoptions",
            "https://consent.google.com/ml?continue=https://www.google.com/",
            "https://www.google.com/accounts/Logout2",
            "https://google.com/accounts/SetSID",
            "https://www.google.com/sorry/index?continue=https://m.youtube.com/",
            "https://ipv4.google.com/sorry/index",
            "https://ipv6.google.com/sorry/index"
        )
    }

    @Test
    fun `the country domains of Google stay for the same pages`() {
        GOOGLE_COUNTRY_DOMAINS.forEach {
            stay(
                "https://accounts.$it/accounts/SetSID",
                "https://consent.$it/ml",
                "https://www.$it/accounts/Logout2",
                "https://$it/sorry/index"
            )
        }
        listOf("google.fr", "google.co.uk", "google.com.br", "google.cat").forEach {
            assertEquals(it, true, it in GOOGLE_COUNTRY_DOMAINS)
        }
    }

    @Test
    fun `characters that a query may hold do not send a page of Google away`() {
        stay("https://accounts.google.com/signin?flow=a|b&x={y}&z=^`[0]")
    }

    @Test
    fun `other sites leave as they are`() {
        leave(
            "https://example.org/",
            "http://example.org:8080/a?b=c#d",
            "https://linktr.ee/name",
            "https://www.instagram.com/name/",
            "https://goo.gle/abc",
            "https://192.168.1.1/",
            "https://[::1]/",
            "https://under_score.example.org/"
        )
    }

    @Test
    fun `the rest of Google and of YouTube's family leaves`() {
        leave(
            "https://www.google.com/",
            "https://www.google.com/search?q=youtube",
            "https://www.google.com/maps",
            "https://ipv4.google.com/search?q=youtube",
            "https://www.google.com/url?q=https://example.org/",
            "https://www.google.com/accounts",
            "https://www.google.fr/url?q=/accounts/",
            "https://docs.google.com/forms/d/e/abc/viewform",
            "https://developers.google.com/",
            "https://support.google.com/accounts/answer/1",
            "https://policies.google.com/privacy",
            "https://sites.google.com/view/a",
            "https://music.youtube.com/watch?v=abc",
            "https://studio.youtube.com/",
            "https://www.youtube-nocookie.com/embed/abc"
        )
    }

    @Test
    fun `hosts that look like the ones kept leave`() {
        leave(
            "https://accounts.google.com.example.org/",
            "https://accounts.google.co/",
            "https://accounts.google.zz/",
            "https://accounts.google.com.example/",
            "https://accounts-google.com/",
            "https://evilaccounts.google.example/",
            "https://accounts.google.com./",
            "https://googleaccounts.com/",
            "https://youtube.com.example.org/",
            "https://evilyoutube.com/",
            "https://m.youtube.com.example.org/",
            "https://www.google.com.example.org/accounts/",
            "https://example.org/accounts.google.com",
            "https://example.org/?continue=https://accounts.google.com/",
            "https://example.org#@accounts.google.com",
            // A Cyrillic letter in place of the first o, as the engine may write it.
            "https://y\u043Eutube.com/",
            "https://accounts.go\u043Egle.com/",
            "https://xn--yutube-wqf.com/"
        )
    }

    @Test
    fun `an unusual origin leaves, even with a host that is kept`() {
        leave(
            "https://accounts.google.com@example.org/",
            "https://example.org@accounts.google.com/",
            "https://youtube.com:8443/",
            "http://youtube.com:443/",
            "https://youtube.com\\@example.org/",
            "https://%79outube.com/",
            "https:youtube.com"
        )
    }

    @Test
    fun `only http and https addresses ever leave`() {
        stay(
            "",
            "about:blank",
            "javascript:alert(1)",
            "data:text/html,a",
            "blob:https://example.org/1",
            "file:///etc/hosts",
            "content://example.org/1",
            "intent://example.org/#Intent;scheme=https;end",
            "vnd.youtube:abc",
            "market://details?id=a",
            "mailto:a@example.org",
            "tel:123",
            "moz-extension://abc/page.html",
            "httpx://example.org/"
        )
    }

    @Test
    fun `the redirect page of YouTube gives the address it leads to`() {
        listOf("youtube.com", "www.youtube.com", "m.youtube.com").forEach { host ->
            assertEquals(
                "https://example.org/a?b=c&d=e#f",
                browserAddress(
                    "https://$host/redirect?event=video_description&redir_token=t" +
                        "&q=https%3A%2F%2Fexample.org%2Fa%3Fb%3Dc%26d%3De%23f&v=abc"
                )
            )
        }
        assertEquals(
            "http://example.org/",
            browserAddress("https://www.youtube.com/redirect?q=http://example.org/")
        )
    }

    @Test
    fun `a redirect page that leads nowhere else, or not to the web, stays`() {
        stay(
            "https://www.youtube.com/redirect",
            "https://www.youtube.com/redirect?q=",
            "https://www.youtube.com/redirect?q=example.org",
            "https://www.youtube.com/redirect?q=javascript%3Aalert(1)",
            "https://www.youtube.com/redirect?q=intent%3A%2F%2Fexample.org",
            "https://www.youtube.com/redirect?q=https%3A%2F%2Fm.youtube.com%2Fwatch%3Fv%3Da",
            "https://www.youtube.com/watch?q=https%3A%2F%2Fexample.org%2F"
        )
    }

    @Test
    fun `the redirect of another host is not followed`() {
        val address = "https://example.org/redirect?q=https%3A%2F%2Fexample.net%2F"

        assertEquals(address, browserAddress(address))
    }

    @Test
    fun `what leaves is never a link that Vesprel takes from another app`() {
        listOf(
            "https://youtube.com:8443/",
            "https://a@youtube.com/",
            "https://youtube.com./",
            "https://www.youtube.com/redirect?q=https%3A%2F%2Fa%40youtu.be%2F",
            "https://example.org/"
        ).forEach { address ->
            val sent = browserAddress(address)

            assertEquals(address, null, youtubeAddress(checkNotNull(sent)))
        }
    }

    private fun stay(vararg addresses: String) =
        addresses.forEach { assertEquals(it, null, browserAddress(it)) }

    private fun leave(vararg addresses: String) =
        addresses.forEach { assertEquals(it, it, browserAddress(it)) }
}
