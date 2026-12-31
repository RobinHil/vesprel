package io.github.robinhil.vesprel

import android.util.Log

private const val ID = "uBlock0@raymondhill.net"
private const val TAG = "Vesprel"

/** Mozilla's address for the latest signed package. */
private const val LATEST =
    "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

/**
 * uBlock Origin, installed from [packageUrl] when missing. No YouTube page is requested before it
 * is installed (D003): opening the home page is the last step of that. Whether it is installed or
 * enabled is always asked to the engine.
 */
class Blocker(private val engine: Engine, packageUrl: String? = null) {
    enum class State { CHECKING, INSTALLING, FAILED, INSTALLED }

    private val source = packageUrl ?: LATEST
    private var observer: ((State) -> Unit)? = null
    private var state = State.CHECKING
        set(value) {
            field = value
            observer?.invoke(value)
        }

    init {
        check()
    }

    /** Tells [observer] the current state at once, then every change. */
    fun observe(observer: (State) -> Unit) {
        this.observer = observer
        observer(state)
    }

    fun stopObserving() {
        observer = null
    }

    fun retry() {
        if (state != State.FAILED) return
        state = State.INSTALLING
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
            onFailure = { state = State.FAILED }
        )
    }

    private fun install() {
        state = State.INSTALLING
        engine.installExtension(source, ::isUblock) { installed ->
            if (installed == null) state = State.FAILED else openHome(installed)
        }
    }

    /**
     * For an extension found installed: the page does not wait for the update, and a fresh
     * installation needs none.
     */
    private fun start(installed: Extension) {
        openHome(installed)
        engine.updateExtension(ID, ::isUblock) { updated -> updated?.let(::log) }
    }

    private fun openHome(ublock: Extension) {
        log(ublock)
        engine.openHome()
        state = State.INSTALLED
    }

    private fun isUblock(id: String) = id == ID

    private fun log(ublock: Extension) {
        Log.i(TAG, "uBlock Origin ${ublock.version}, enabled: ${ublock.enabled}")
    }
}
