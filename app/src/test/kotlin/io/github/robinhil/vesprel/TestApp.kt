package io.github.robinhil.vesprel

import android.content.Context
import android.view.View
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.net.HttpURLConnection
import java.net.URI

class TestApp : VesprelApp() {
    override val engine = FakeEngine()
    override val releases = FakeFeed()
    override val apks = FakeApks()
    override val installer = FakeInstaller()
}

/** A download as a test tells it: nothing ends until the test says so. */
class FakeApks : ApkStore {
    var clears = 0
        private set

    /** The releases asked to be downloaded, in order. */
    val fetched = mutableListOf<Release>()

    private var pending: ((File?) -> Unit)? = null

    override fun clear() {
        clears++
    }

    override fun fetch(release: Release, answer: (File?) -> Unit) {
        fetched += release
        pending = answer
    }

    fun end(apk: File?) = checkNotNull(pending)(apk)
}

/** Android's installer as a test tells it: nothing happens until the test says so. */
class FakeInstaller : Installer {
    /** One per installation asked, in order. */
    val installations = mutableListOf<Installation>()

    override fun install(apk: File, committed: () -> Unit, answer: (InstallResult) -> Unit) {
        installations += Installation(apk, committed, answer)
    }

    class Installation(val apk: File, val commit: () -> Unit, val end: (InstallResult) -> Unit)
}

/**
 * An answer of a server, made up: no request leaves the machine. With a [failure], the connection
 * is cut after the [body].
 */
class FakeConnection(
    private val status: Int,
    private val body: String = "",
    private val failure: IOException? = null
) : HttpURLConnection(URI("https://example.org").toURL()) {
    var disconnected = false
        private set

    override fun getResponseCode() = status

    override fun getInputStream(): InputStream {
        val received = ByteArrayInputStream(body.toByteArray())
        val cut = failure ?: return received
        return SequenceInputStream(
            received,
            object : InputStream() {
                override fun read(): Int = throw cut
            }
        )
    }

    override fun connect() = Unit

    override fun disconnect() {
        disconnected = true
    }

    override fun usingProxy() = false
}

/** GitHub as a test tells it: nothing is answered until the test does. */
class FakeFeed : ReleaseFeed {
    var requests = 0
        private set

    private var pending: ((String?) -> Unit)? = null

    override fun latest(answer: (String?) -> Unit) {
        requests++
        pending = answer
    }

    fun answer(body: String?) = checkNotNull(pending)(body)
}

/** What GitHub answers for a release tagged [tag] that holds [files]. */
fun releaseJson(tag: String, files: List<String> = releaseFiles(tag.removePrefix("v"))): String {
    val assets = files.joinToString {
        """{"name": "$it", "browser_download_url": "https://example.org/$it"}"""
    }
    return """{"tag_name": "$tag", "assets": [$assets]}"""
}

fun releaseFiles(version: String) = listOf("vesprel-$version.apk", "vesprel-$version.apk.sha256")

/** uBlock Origin as a test engine tells it. */
val UBLOCK = Extension(version = "1.77.4", enabled = true)

class FakeEngine : Engine {
    val created = mutableListOf<View>()
    val released = mutableListOf<View>()

    var homeRequests = 0
        private set

    /** The addresses asked for, in order. */
    val opened = mutableListOf<String>()

    var reloads = 0
        private set

    /** How many times the previous page was asked for. */
    var backs = 0
        private set

    private val canGoBack = Observed(false)

    /** Who asked to be told of [canGoBack] and has not left. */
    val backObservers = mutableSetOf<(Boolean) -> Unit>()

    private val screen = Observed(ScreenRequest())

    /** Who asked to be told what the page asks of the screen and has not left. */
    val screenObservers = mutableSetOf<(ScreenRequest) -> Unit>()

    /** How many times the page was asked to leave full screen. */
    var fullScreenExits = 0
        private set

    /** The package addresses asked to be installed, in order. */
    val installations = mutableListOf<String>()

    var updates = 0
        private set

    /** The states asked of the extension, in order. */
    val switches = mutableListOf<Boolean>()

    /** The answer of the last installation or update to the engine's permission prompt. */
    lateinit var acceptsPrompt: (String) -> Boolean
        private set

    private val searches = ArrayDeque<(Result<Extension?>) -> Unit>()
    private var install: ((Extension?) -> Unit)? = null
    private var update: ((Extension?) -> Unit)? = null
    private var switch: ((Extension?) -> Unit)? = null

    override fun createView(context: Context) = View(context).also(created::add)

    override fun releaseView(view: View) {
        released += view
    }

    override fun openHome() {
        homeRequests++
    }

    override fun open(address: String) {
        opened += address
    }

    override fun reload() {
        reloads++
    }

    override fun observeCanGoBack(observer: (Boolean) -> Unit) {
        backObservers += observer
        canGoBack.observe(observer)
    }

    override fun stopObservingCanGoBack(observer: (Boolean) -> Unit) {
        backObservers -= observer
        canGoBack.stopObserving(observer)
    }

    override fun goBack() {
        backs++
    }

    override fun observeScreen(observer: (ScreenRequest) -> Unit) {
        screenObservers += observer
        screen.observe(observer)
    }

    override fun stopObservingScreen(observer: (ScreenRequest) -> Unit) {
        screenObservers -= observer
        screen.stopObserving(observer)
    }

    override fun exitFullScreen() {
        fullScreenExits++
    }

    override fun findExtension(id: String, answer: (Result<Extension?>) -> Unit) {
        searches += answer
    }

    override fun installExtension(
        url: String,
        accept: (id: String) -> Boolean,
        done: (Extension?) -> Unit
    ) {
        check(install == null) { "Already installing" }
        installations += url
        acceptsPrompt = accept
        install = done
    }

    override fun updateExtension(
        id: String,
        accept: (id: String) -> Boolean,
        done: (Extension?) -> Unit
    ) {
        updates++
        acceptsPrompt = accept
        update = done
    }

    override fun setExtensionEnabled(id: String, enabled: Boolean, done: (Extension?) -> Unit) {
        check(switch == null) { "Already switching" }
        switches += enabled
        switch = done
    }

    /** A page was opened or left, as the engine tells it. */
    fun tellCanGoBack(value: Boolean) {
        canGoBack.value = value
    }

    /** The page asked something of the screen, as the engine tells it. */
    fun tellScreen(request: ScreenRequest) {
        screen.value = request
    }

    /** Answers the oldest pending search, as the engine does some time after it was asked. */
    fun answerSearch(installed: Extension?) = searches.removeFirst()(Result.success(installed))

    fun failSearch() = searches.removeFirst()(Result.failure(IllegalStateException()))

    fun endInstallation(installed: Extension?) {
        val done = checkNotNull(install)
        install = null
        done(installed)
    }

    fun endUpdate(updated: Extension?) {
        val done = checkNotNull(update)
        update = null
        done(updated)
    }

    fun endSwitch(changed: Extension?) {
        val done = checkNotNull(switch)
        switch = null
        done(changed)
    }
}
