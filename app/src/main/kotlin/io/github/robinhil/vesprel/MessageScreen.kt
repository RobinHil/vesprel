package io.github.robinhil.vesprel

import android.view.View
import android.widget.Button
import android.widget.TextView

/** What the button of a message screen says and does. */
class Action(val label: Int, val run: () -> Unit)

/** The layout of the screens that take the place of the page: screens 02, 03, 04 and 06. */
class MessageScreen(private val view: View) {
    init {
        view.fitBetweenBars()
    }

    /** Without an [action], the spinner: something goes on and there is nothing to tap. */
    fun show(title: Int, text: Int, action: Action? = null) {
        view.findViewById<TextView>(R.id.message_title).setText(title)
        view.findViewById<TextView>(R.id.message_text).setText(text)
        view.findViewById<View>(R.id.spinner).showIf(action == null)
        val button = view.findViewById<Button>(R.id.message_button)
        button.showIf(action != null)
        if (action != null) {
            button.setText(action.label)
            button.setOnClickListener { action.run() }
        }
        view.showIf(true)
    }

    fun hide() = view.showIf(false)
}
