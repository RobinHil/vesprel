package io.github.robinhil.vesprel

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

class MainActivity : Activity() {
    private val app get() = application as VesprelApp
    private lateinit var pageView: View

    /** Registered only while there is a previous page: without it, Android leaves the app. */
    private val previousPage = OnBackInvokedCallback { app.engine.goBack() }

    // Kept: each one leaves in onDestroy, unless the next activity has already taken its place.
    private val blockerObserver: (Blocker.State) -> Unit = ::show
    private val backObserver: (Boolean) -> Unit = ::takeBackGesture
    private val updateObserver: (UpdateState) -> Unit = ::showUpdate

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        app.blockerUrl = intent.blockerUrl

        val page = findViewById<ViewGroup>(R.id.page)
        findViewById<View>(R.id.browser).fitBetweenBars()
        pageView = app.engine.createView(this)
        // By default Android leaves a view without an id out of autofill: password managers would
        // see neither the web fields nor the site.
        pageView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        page.addView(pageView)

        findViewById<View>(R.id.message).fitBetweenBars()
        findViewById<View>(R.id.retry).setOnClickListener { app.blocker.retry() }
        findViewById<View>(R.id.update_button).setOnClickListener { app.updater.download() }
        app.blocker.observe(blockerObserver)
        app.engine.observeCanGoBack(backObserver)
        app.updater.observe(updateObserver)
        // A new activity, not a restored one: its intent has not been followed yet, and a task
        // cleared under Android's confirmation took it along.
        if (savedInstanceState == null) {
            app.updater.leaveInstall()
            openLink(intent)
        }
    }

    // singleTask: whatever was above this activity is gone, Android's confirmation included.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        app.updater.leaveInstall()
        openLink(intent)
    }

    override fun onStart() {
        super.onStart()
        app.updater.screenShown()
    }

    override fun onStop() {
        app.updater.screenHidden()
        super.onStop()
    }

    override fun onDestroy() {
        app.blocker.stopObserving(blockerObserver)
        app.engine.stopObservingCanGoBack(backObserver)
        app.updater.stopObserving(updateObserver)
        app.engine.releaseView(pageView)
        super.onDestroy()
    }

    /** Another app chose what [intent] holds: only a page of YouTube is taken from it (F4). */
    private fun openLink(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return
        // Back from the recent apps after the activity was closed: the link was already followed.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.dataString?.let(::youtubeAddress)?.let(app.blocker::open)
    }

    private fun takeBackGesture(take: Boolean) {
        if (take) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                previousPage
            )
        } else {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(previousPage)
        }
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

    /** The strip above the page, shown only when there is a newer release. */
    private fun showUpdate(state: UpdateState) {
        findViewById<View>(R.id.update).showIf(state != UpdateState.None)
        val release = (state as? UpdateState.Available)?.release
        val version = findViewById<TextView>(R.id.update_version)
        version.showIf(release != null)
        findViewById<View>(R.id.update_button).showIf(release != null)
        if (release != null) version.text = getString(R.string.update_version, release.version)
        findViewById<TextView>(R.id.update_title).setText(
            when (state) {
                UpdateState.None, is UpdateState.Available -> R.string.update_available
                UpdateState.Downloading, is UpdateState.Installing -> R.string.update_downloading
                UpdateState.Failed -> R.string.update_failed
            }
        )
    }

    private fun setMessage(title: Int, text: Int) {
        findViewById<TextView>(R.id.message_title).setText(title)
        findViewById<TextView>(R.id.message_text).setText(text)
    }

    private fun View.showIf(shown: Boolean) {
        visibility = if (shown) View.VISIBLE else View.GONE
    }
}
