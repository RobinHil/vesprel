package io.github.robinhil.vesprel

import android.content.Context
import android.view.View

class TestApp : VesprelApp() {
    override val engine = FakeEngine()
}

class FakeEngine : Engine {
    val created = mutableListOf<View>()
    val released = mutableListOf<View>()

    override fun createView(context: Context) = View(context).also(created::add)

    override fun releaseView(view: View) {
        released += view
    }
}
