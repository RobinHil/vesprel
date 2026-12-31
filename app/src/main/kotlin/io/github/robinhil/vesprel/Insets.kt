package io.github.robinhil.vesprel

import android.view.View
import android.view.WindowInsets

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
