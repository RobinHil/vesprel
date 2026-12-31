package io.github.robinhil.vesprel

/** A value that one observer follows at a time: the activity on screen. */
class Observed<T>(initial: T) {
    private var observer: ((T) -> Unit)? = null

    var value = initial
        set(value) {
            field = value
            observer?.invoke(value)
        }

    /** Tells [observer] the value at once, then at each change. */
    fun observe(observer: (T) -> Unit) {
        this.observer = observer
        observer(value)
    }

    /**
     * Only the current observer can leave: Android may create the next activity, which observes,
     * before it destroys the previous one.
     */
    fun stopObserving(observer: (T) -> Unit) {
        if (this.observer == observer) this.observer = null
    }
}
