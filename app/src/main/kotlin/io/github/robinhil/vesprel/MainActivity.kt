package io.github.robinhil.vesprel

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets

class MainActivity : Activity() {
    private val engine get() = (application as VesprelApp).engine
    private lateinit var pageView: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val page = findViewById<ViewGroup>(R.id.page)
        page.setOnApplyWindowInsetsListener(::fitBetweenBars)
        pageView = engine.createView(this)
        page.addView(pageView)
    }

    override fun onDestroy() {
        engine.releaseView(pageView)
        super.onDestroy()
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
