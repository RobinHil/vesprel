package io.github.robinhil.vesprel

import android.view.View

fun View.showIf(shown: Boolean) {
    visibility = if (shown) View.VISIBLE else View.GONE
}
