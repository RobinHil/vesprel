package io.github.robinhil.vesprel

import android.net.Uri
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** The hosts whose links Vesprel opens (F4). The intent filter of the manifest lists them too. */
private val YOUTUBE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be")

/** The hosts whose `/redirect` page sends the reader to the address in its `q` parameter. */
private val REDIRECT_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com")

private val GOOGLE_DOMAINS = listOf("google.com") + GOOGLE_COUNTRY_DOMAINS

/**
 * The hosts whose pages Vesprel shows (D020): YouTube, and what Google uses to sign in, sign out,
 * change account, check a second step, recover an account and ask for consent. Whole names only:
 * a page shown here has no address bar to tell a look-alike apart.
 */
private val PAGE_HOSTS: Set<String> = buildSet {
    addAll(YOUTUBE_HOSTS)
    add("accounts.youtube.com")
    add("consent.youtube.com")
    add("myaccount.google.com")
    add("gds.google.com")
    GOOGLE_DOMAINS.forEach {
        add("accounts.$it")
        add("consent.$it")
    }
}

/** On the search hosts of Google, only these paths belong to an account: the rest leaves. */
private val SEARCH_HOSTS: Set<String> =
    GOOGLE_DOMAINS.flatMap { listOf(it, "www.$it") }.toSet() +
        // Google also serves its "unusual traffic" page from these.
        setOf("ipv4.google.com", "ipv6.google.com")
private val ACCOUNT_PATHS = listOf("/accounts/", "/sorry/")

private val WEB_SCHEME = Regex("^https?:", RegexOption.IGNORE_CASE)

/** The origin and the path of a web address: its query may hold what [URI] refuses. */
private val ORIGIN_AND_PATH = Regex("^(https?://[^/?#]*)([^?#]*)", RegexOption.IGNORE_CASE)

/**
 * The https address to load for [address] when it is a page of YouTube, or null. The answer is
 * rebuilt from the checked parts: the engine cannot read in it another host than the one checked.
 */
fun youtubeAddress(address: String): String? {
    val uri = webAddress(address) ?: return null
    val host = uri.host.lowercase(Locale.ROOT)
    if (host !in YOUTUBE_HOSTS) return null
    // Another app must not use Vesprel to reach another site. The engine resolves dot segments,
    // which would hide the path checked here: no page of YouTube is written with them.
    if (uri.path.split('/').any { it == "." || it == ".." }) return null
    if (host in REDIRECT_HOSTS && isRedirectPath(uri.path)) return null
    val query = uri.rawQuery?.let { "?$it" }.orEmpty()
    val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
    return "https://$host${uri.rawPath}$query$fragment"
}

/**
 * The address to hand to the phone's browser instead of loading [address] as a page, or null when
 * Vesprel loads it. Only http and https addresses leave. YouTube's redirect page is skipped: what
 * leaves is where it leads.
 */
fun browserAddress(address: String): String? {
    val target = redirectTarget(address) ?: address
    return target.takeIf { WEB_SCHEME.containsMatchIn(it) && !isShownHere(it) }
}

/** Whether [address] is a page of [PAGE_HOSTS]; anything unusual in its origin says no. */
private fun isShownHere(address: String): Boolean {
    val (host, path) = hostAndPath(address) ?: return false
    return host in PAGE_HOSTS || (host in SEARCH_HOSTS && ACCOUNT_PATHS.any(path::startsWith))
}

/** What the redirect page of YouTube at [address] leads to, or null when it is not that page. */
private fun redirectTarget(address: String): String? {
    val (host, path) = hostAndPath(address) ?: return null
    if (host !in REDIRECT_HOSTS || !isRedirectPath(path)) return null
    return Uri.parse(address).getQueryParameter("q")
}

private fun isRedirectPath(path: String) = path.trim('/') == "redirect"

private fun hostAndPath(address: String): Pair<String, String>? {
    val (origin, path) = ORIGIN_AND_PATH.find(address)?.destructured ?: return null
    val host = webAddress(origin)?.host ?: return null
    return host.lowercase(Locale.ROOT) to path
}

/** [address] when it is a plain web one: http or https, a host, no user name, the usual port. */
private fun webAddress(address: String): URI? {
    val uri = try {
        URI(address)
    } catch (_: URISyntaxException) {
        return null
    }
    val usualPort = when (uri.scheme?.lowercase(Locale.ROOT)) {
        "http" -> 80
        "https" -> 443
        else -> return null
    }
    return uri.takeIf {
        it.host != null && it.rawUserInfo == null && (it.port == -1 || it.port == usualPort)
    }
}
