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

    /**
     * [apk] is the file of [release] and passed every check. The file is deleted once Android holds
     * its own copy and can show its confirmation.
     */
    data class Installing(val release: Release, val apk: File) : UpdateState

    data object Failed : UpdateState
}

/**
 * Looks once for a release newer than the [installed] version, and downloads and installs it when
 * asked (D006). A check that fails is the same as no update.
 */
class Updater(
    feed: ReleaseFeed,
    installed: String,
    private val apks: ApkStore,
    private val installer: Installer
) {
    private val state = Observed<UpdateState>(UpdateState.None)

    // A count: Android may show the next activity before it stops the previous one.
    private var screens = 0

    /** The installation handed to Android. What an earlier one answers is ignored. */
    private var installation: Any? = null

    /** Whether Android was asked to confirm [installation]. */
    private var committed = false

    /** Android was asked while the app was out of sight, so it blocks that confirmation. */
    private var blocked = false

    init {
        apks.clear()
        feed.latest { body ->
            val release = body?.let { newerRelease(it, installed) }
            if (release != null) state.value = UpdateState.Available(release)
        }
    }

    /**
     * Downloads and checks the available release, then installs it. Does nothing when none is
     * waiting.
     */
    fun download() {
        val release = (state.value as? UpdateState.Available)?.release ?: return
        state.value = UpdateState.Downloading
        apks.fetch(release) { apk ->
            state.value = apk?.let { UpdateState.Installing(release, it) } ?: UpdateState.Failed
            install()
        }
    }

    /**
     * An activity of the app is visible. Android blocks a confirmation asked from the background,
     * so an installation waits for this.
     */
    fun screenShown() {
        screens++
        // Ask again: the file is still there.
        if (blocked) {
            blocked = false
            installation = null
        }
        install()
    }

    fun screenHidden() {
        screens--
    }

    /**
     * Android's confirmation was removed from the screen without an answer, which counts as
     * declining it. Does nothing before Android was asked.
     */
    fun leaveInstall() {
        val release = (state.value as? UpdateState.Installing)?.release ?: return
        if (committed) end(UpdateState.Available(release))
    }

    /** Tells [observer] where the update stands at once, then at each change. */
    fun observe(observer: (UpdateState) -> Unit) = state.observe(observer)

    /** Does nothing when another observer took the place of [observer]. */
    fun stopObserving(observer: (UpdateState) -> Unit) = state.stopObserving(observer)

    private fun install() {
        val installing = state.value as? UpdateState.Installing ?: return
        if (screens == 0 || installation != null) return
        val current = Any()
        installation = current
        installer.install(
            installing.apk,
            committed = {
                if (installation === current) {
                    if (screens == 0) {
                        blocked = true
                    } else {
                        committed = true
                        apks.clear()
                    }
                }
            },
            answer = { result ->
                if (installation === current) {
                    end(
                        when (result) {
                            InstallResult.INSTALLED -> UpdateState.None
                            InstallResult.DECLINED -> UpdateState.Available(installing.release)
                            InstallResult.FAILED -> UpdateState.Failed
                        }
                    )
                }
            }
        )
    }

    private fun end(next: UpdateState) {
        installation = null
        committed = false
        blocked = false
        apks.clear()
        state.value = next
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
