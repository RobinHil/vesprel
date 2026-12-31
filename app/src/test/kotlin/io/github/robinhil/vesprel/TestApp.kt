package io.github.robinhil.vesprel

import android.content.Context
import android.view.View

class TestApp : VesprelApp() {
    override val engine = FakeEngine()
}

class FakeEngine : Engine {
    val created = mutableListOf<View>()
    val released = mutableListOf<View>()

    var homeRequests = 0
        private set

    /** The package addresses asked to be installed, in order. */
    val installations = mutableListOf<String>()

    lateinit var acceptsPrompt: (String) -> Boolean
        private set

    private var find: ((Boolean?) -> Unit)? = null
    private var install: ((Boolean) -> Unit)? = null

    override fun createView(context: Context) = View(context).also(created::add)

    override fun releaseView(view: View) {
        released += view
    }

    override fun openHome() {
        homeRequests++
    }

    override fun findExtension(id: String, answer: (Boolean?) -> Unit) {
        check(find == null) { "Already asked" }
        find = answer
    }

    override fun installExtension(
        url: String,
        accept: (id: String) -> Boolean,
        done: (Boolean) -> Unit
    ) {
        check(install == null) { "Already installing" }
        installations += url
        acceptsPrompt = accept
        install = done
    }

    /** Answers the pending search, as the engine does some time after it was asked. */
    fun answerSearch(found: Boolean?) {
        val answer = checkNotNull(find)
        find = null
        answer(found)
    }

    fun endInstallation(success: Boolean) {
        val done = checkNotNull(install)
        install = null
        done(success)
    }
}
