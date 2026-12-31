package io.github.robinhil.vesprel

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.TextView

class MainActivity : Activity() {
    private val app get() = application as VesprelApp
    private lateinit var pageView: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val page = findViewById<ViewGroup>(R.id.page)
        page.setOnApplyWindowInsetsListener(::fitBetweenBars)
        pageView = app.engine.createView(this)
        // By default Android leaves a view without an id out of autofill: password managers would
        // see neither the web fields nor the site.
        pageView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        page.addView(pageView)

        findViewById<View>(R.id.message).setOnApplyWindowInsetsListener(::fitBetweenBars)
        findViewById<View>(R.id.retry).setOnClickListener { app.blocker.retry() }
        app.blocker.observe(::show)
    }

    override fun onDestroy() {
        app.blocker.stopObserving()
        app.engine.releaseView(pageView)
        super.onDestroy()
    }

    /** The message screen covers the page as long as uBlock Origin is not installed. */
    private fun show(state: Blocker.State) {
        val installing = state == Blocker.State.INSTALLING
        val failed = state == Blocker.State.FAILED
        val message = installing || failed
        // Behind the bars, and the color Android gives to the three-button navigation bar.
        window.setBackgroundDrawableResource(if (message) R.color.background else R.color.bars)
        findViewById<View>(R.id.message).showIf(message)
        findViewById<View>(R.id.spinner).showIf(installing)
        findViewById<View>(R.id.retry).showIf(failed)
        if (installing) {
            setMessage(R.string.installing_title, R.string.installing_text)
        } else if (failed) {
            setMessage(R.string.install_failed_title, R.string.check_connection)
        }
    }

    private fun setMessage(title: Int, text: Int) {
        findViewById<TextView>(R.id.message_title).setText(title)
        findViewById<TextView>(R.id.message_text).setText(text)
    }

    private fun View.showIf(shown: Boolean) {
        visibility = if (shown) View.VISIBLE else View.GONE
    }

    /** The app draws edge to edge: the page must leave room for the bars and the keyboard. */
    private fun fitBetweenBars(view: View, insets: WindowInsets): WindowInsets {
        val taken = insets.getInsets(
            WindowInsets.Type.systemBars() or
                WindowInsets.Type.displayCutout() or
                WindowInsets.Type.ime()
        )
        view.setPadding(taken.left, taken.top, taken.right, taken.bottom)
        return WindowInsets.CONSUMED
    }
}
