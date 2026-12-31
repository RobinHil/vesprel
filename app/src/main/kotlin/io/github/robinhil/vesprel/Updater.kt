package io.github.robinhil.vesprel

import java.io.File
import org.json.JSONException
import org.json.JSONObject

/** A release newer than the installed version, with the two files it must hold. */
data class Release(val version: String, val apkUrl: String, val sha256Url: String)

/** Where the update stands, for this launch. */
sealed interface UpdateState {
    data object None : UpdateState

    data class Available(val release: Release) : UpdateState

    data object Downloading : UpdateState

    /** [apk] is the file of [release] and passed every check: it is ready to be installed. */
    data class Installing(val release: Release, val apk: File) : UpdateState

    data object Failed : UpdateState
}

/**
 * Looks once for a release newer than the [installed] version, and downloads it when asked (D006).
 * A check that fails is the same as no update.
 */
class Updater(feed: ReleaseFeed, installed: String, private val apks: ApkStore) {
    private val state = Observed<UpdateState>(UpdateState.None)

    init {
        apks.clear()
        feed.latest { body ->
            val release = body?.let { newerRelease(it, installed) }
            if (release != null) state.value = UpdateState.Available(release)
        }
    }

    /** Downloads and checks the available release. Does nothing when none is waiting. */
    fun download() {
        val release = (state.value as? UpdateState.Available)?.release ?: return
        state.value = UpdateState.Downloading
        apks.fetch(release) { apk ->
            state.value = apk?.let { UpdateState.Installing(release, it) } ?: UpdateState.Failed
        }
    }

    /** Tells [observer] where the update stands at once, then at each change. */
    fun observe(observer: (UpdateState) -> Unit) = state.observe(observer)

    /** Does nothing when another observer took the place of [observer]. */
    fun stopObserving(observer: (UpdateState) -> Unit) = state.stopObserving(observer)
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
