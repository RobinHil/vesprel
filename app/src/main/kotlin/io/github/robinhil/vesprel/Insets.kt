package io.github.robinhil.vesprel

import android.view.View
import android.view.WindowInsets
import kotlin.math.max

/** The app draws edge to edge: a view must leave room for the bars and the keyboard. */
fun View.fitBetweenBars() = setOnApplyWindowInsetsListener { view, insets ->
    val taken = insets.getInsets(
        WindowInsets.Type.systemBars() or
            WindowInsets.Type.displayCutout() or
            WindowInsets.Type.ime()
    )
    view.setPadding(taken.left, taken.top, taken.right, taken.bottom)
    WindowInsets.CONSUMED
}

/**
 * In full screen the bars are hidden. Only the camera hole is left clear, on both sides so that the
 * video stays centered.
 */
fun View.fitFullScreen() = setOnApplyWindowInsetsListener { view, insets ->
    val hole = insets.getInsets(WindowInsets.Type.displayCutout())
    val side = max(hole.left, hole.right)
    val end = max(hole.top, hole.bottom)
    view.setPadding(side, end, side, end)
    WindowInsets.CONSUMED
}
