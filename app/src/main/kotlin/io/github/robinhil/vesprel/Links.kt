package io.github.robinhil.vesprel

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** The hosts whose links Vesprel opens (F4). The intent filter of the manifest lists them too. */
private val YOUTUBE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be")

/**
 * The https address to load for [address] when it is a page of YouTube, or null. The answer is
 * rebuilt from the checked parts: the engine cannot read in it another host than the one checked.
 */
fun youtubeAddress(address: String): String? {
    val uri = webAddress(address) ?: return null
    val host = uri.host.lowercase(Locale.ROOT)
    if (host !in YOUTUBE_HOSTS) return null
    val query = uri.rawQuery?.let { "?$it" }.orEmpty()
    val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
    return "https://$host${uri.rawPath}$query$fragment"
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
