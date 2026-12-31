package io.github.robinhil.vesprel

import android.util.Log

private const val ID = "uBlock0@raymondhill.net"
private const val TAG = "Vesprel"

/** Mozilla's address for the latest signed package. */
private const val LATEST =
    "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

/**
 * uBlock Origin, installed from [packageUrl] when missing. No YouTube page is requested before it
 * is installed (D003): opening the first page is the last step of that. Whether it is installed or
 * enabled is always asked to the engine.
 */
class Blocker(private val engine: Engine, packageUrl: String? = null) {
    enum class State { CHECKING, INSTALLING, FAILED, INSTALLED }

    private val source = packageUrl ?: LATEST
    private val state = Observed(State.CHECKING)

    /** The page asked for while uBlock Origin was not known to be installed. */
    private var waiting: String? = null

    init {
        check()
    }

    /** Tells [observer] the current state at once, then every change. */
    fun observe(observer: (State) -> Unit) = state.observe(observer)

    /** Does nothing when another observer took the place of [observer]. */
    fun stopObserving(observer: (State) -> Unit) = state.stopObserving(observer)

    /** Shows [address], at once or once uBlock Origin is installed. The last one asked wins. */
    fun open(address: String) {
        if (state.value == State.INSTALLED) engine.open(address) else waiting = address
    }

    fun retry() {
        if (state.value != State.FAILED) return
        state.value = State.INSTALLING
        check()
    }

    /** Answers uBlock Origin, or null when it is not installed or the engine cannot tell. */
    fun read(answer: (Extension?) -> Unit) = engine.findExtension(ID) { answer(it.getOrNull()) }

    /**
     * Turns uBlock Origin on or off and reloads the page. Answers its state as the engine tells
     * it afterwards, a failed change included.
     */
    fun setEnabled(enabled: Boolean, done: (Extension?) -> Unit) {
        engine.setExtensionEnabled(ID, enabled) { changed ->
            if (changed == null) {
                read(done)
            } else {
                log(changed)
                engine.reload()
                done(changed)
            }
        }
    }

    private fun check() = engine.findExtension(ID) { search ->
        search.fold(
            onSuccess = { found -> if (found == null) install() else start(found) },
            onFailure = { state.value = State.FAILED }
        )
    }

    private fun install() {
        state.value = State.INSTALLING
        engine.installExtension(source, ::isUblock) { installed ->
            if (installed == null) state.value = State.FAILED else openFirstPage(installed)
        }
    }

    /**
     * For an extension found installed: the page does not wait for the update, and a fresh
     * installation needs none.
     */
    private fun start(installed: Extension) {
        openFirstPage(installed)
        engine.updateExtension(ID, ::isUblock) { updated -> updated?.let(::log) }
    }

    private fun openFirstPage(ublock: Extension) {
        log(ublock)
        val asked = waiting
        if (asked == null) engine.openHome() else engine.open(asked)
        state.value = State.INSTALLED
    }

    private fun isUblock(id: String) = id == ID

    private fun log(ublock: Extension) {
        Log.i(TAG, "uBlock Origin ${ublock.version}, enabled: ${ublock.enabled}")
    }
}
