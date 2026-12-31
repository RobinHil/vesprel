package io.github.robinhil.vesprel

import org.json.JSONException
import org.json.JSONObject

/** A release newer than the installed version, with the two files it must hold. */
data class Release(val version: String, val apkUrl: String, val sha256Url: String)

/**
 * Looks once for a release newer than the [installed] version (D006). A check that fails is the
 * same as no update.
 */
class Updater(feed: ReleaseFeed, installed: String) {
    private var observer: ((Release?) -> Unit)? = null
    private var available: Release? = null
        set(value) {
            field = value
            observer?.invoke(value)
        }

    init {
        feed.latest { body -> available = body?.let { newerRelease(it, installed) } }
    }

    /** Tells [observer] the update available at once, then when the check answers. */
    fun observe(observer: (Release?) -> Unit) {
        this.observer = observer
        observer(available)
    }

    /**
     * Only the current observer can leave: Android may create the next activity, which observes,
     * before it destroys the previous one.
     */
    fun stopObserving(observer: (Release?) -> Unit) {
        if (this.observer == observer) this.observer = null
    }
}

/**
 * The release that GitHub describes in [body], or null when it cannot be read, is not newer than
 * [installed], or lacks its APK or SHA-256 file. The tag and file names are those a release is
 * published with.
 */
fun newerRelease(body: String, installed: String): Release? = try {
    val release = JSONObject(body)
    val tag = release.getString("tag_name")
    val version = tag.removePrefix("v")
    val assets = release.getJSONArray("assets")
    val files = (0 until assets.length()).map(assets::getJSONObject).associate {
        it.getString("name") to it.getString("browser_download_url")
    }
    val apk = "vesprel-$version.apk"
    val apkUrl = files[apk]
    val sha256Url = files["$apk.sha256"]
    if (tag != version && isNewer(version, installed) && apkUrl != null && sha256Url != null) {
        Release(version, apkUrl, sha256Url)
    } else {
        null
    }
} catch (_: JSONException) {
    null
}

private val VERSION = Regex("""(\d+)\.(\d+)\.(\d+)""")

private val NUMERIC_ORDER = compareBy<List<Int>>({ it[0] }, { it[1] }, { it[2] })

private fun isNewer(version: String, installed: String): Boolean {
    val published = numbers(version) ?: return false
    val current = numbers(installed) ?: return false
    return NUMERIC_ORDER.compare(published, current) > 0
}

private fun numbers(version: String): List<Int>? = VERSION.matchEntire(version)
    ?.destructured
    ?.toList()
    ?.map { it.toIntOrNull() ?: return null }
