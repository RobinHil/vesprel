package io.github.robinhil.vesprel

import android.app.Application

open class VesprelApp : Application() {
    // Lazy: GeckoView's child processes create this class too, and must not start an engine.
    open val engine: Engine by lazy { GeckoEngine(this) }
}
