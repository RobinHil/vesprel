package io.github.robinhil.vesprel

private const val ID = "uBlock0@raymondhill.net"

/** Mozilla's address for the latest signed package. */
private const val PACKAGE =
    "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

/**
 * uBlock Origin. No YouTube page is requested before it is installed (D003): opening the home
 * page is the last step here. Whether it is installed is always asked to the engine.
 */
class Blocker(private val engine: Engine) {
    enum class State { CHECKING, INSTALLING, FAILED, INSTALLED }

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

    private fun check() = engine.findExtension(ID) { found ->
        when (found) {
            true -> openHome()
            false -> install()
            null -> state = State.FAILED
        }
    }

    private fun install() {
        state = State.INSTALLING
        engine.installExtension(PACKAGE, accept = { it == ID }) { installed ->
            if (installed) openHome() else state = State.FAILED
        }
    }

    private fun openHome() {
        engine.openHome()
        state = State.INSTALLED
    }
}
