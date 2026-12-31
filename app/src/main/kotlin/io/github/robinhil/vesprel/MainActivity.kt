package io.github.robinhil.vesprel

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

class MainActivity : Activity() {
    private val app get() = application as VesprelApp
    private lateinit var pageView: View
    private lateinit var message: MessageScreen

    /** Registered only while there is a previous page: without it, Android leaves the app. */
    private val previousPage = OnBackInvokedCallback { app.engine.goBack() }

    /** Registered only in full screen, above [previousPage]: the page does not change. */
    private val leaveFullScreen = OnBackInvokedCallback { app.engine.exitFullScreen() }

    private var fullScreen = false
    private var updateWaits = false
    private var messageShown = false

    // Kept: each one leaves in onDestroy, unless the next activity has already taken its place.
    private val blockerObserver: (Blocker.State) -> Unit = ::show
    private val backObserver: (Boolean) -> Unit = ::takeBackGesture
    private val updateObserver: (UpdateState) -> Unit = ::showUpdate
    private val screenObserver: (ScreenRequest) -> Unit = ::fitScreen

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

        message = MessageScreen(findViewById(R.id.message))
        findViewById<View>(R.id.update_button).setOnClickListener { app.updater.download() }
        app.blocker.observe(blockerObserver)
        app.engine.observeCanGoBack(backObserver)
        app.updater.observe(updateObserver)
        app.engine.observeScreen(screenObserver)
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
        app.engine.stopObservingScreen(screenObserver)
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

    /** A swipe can bring the bars back over a full screen video: the next touch hides them. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        if (fullScreen) window.insetsController?.hide(WindowInsets.Type.systemBars())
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

    /** In full screen the page takes the whole screen, and nothing of the app is shown. */
    private fun fitScreen(request: ScreenRequest) {
        fullScreen = request.fullScreen
        requestedOrientation =
            if (fullScreen) request.orientation else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        showBars(!fullScreen)
        val browser = findViewById<View>(R.id.browser)
        if (fullScreen) browser.fitFullScreen() else browser.fitBetweenBars()
        browser.requestApplyInsets()

        if (fullScreen) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                leaveFullScreen
            )
        } else {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(leaveFullScreen)
        }
        showStrip()
        paintBehindBars()
    }

    /**
     * Hidden bars keep their default behavior: with the transient one, Android takes the first back
     * gesture to show them.
     */
    private fun showBars(shown: Boolean) {
        val controller = window.insetsController ?: return
        val bars = WindowInsets.Type.systemBars()
        if (shown) controller.show(bars) else controller.hide(bars)
        // Over a video their icons are light, in the light theme too.
        val dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val themeIsDark = resources.configuration.isNightModeActive
        controller.setSystemBarsAppearance(if (shown && !themeIsDark) dark else 0, dark)
    }

    /** The message screen covers the page as long as uBlock Origin is not installed. */
    private fun show(state: Blocker.State) {
        when (state) {
            Blocker.State.INSTALLING ->
                message.show(R.string.installing_title, R.string.installing_text)

            Blocker.State.FAILED -> message.show(
                R.string.install_failed_title,
                R.string.check_connection,
                Action(R.string.try_again, app.blocker::retry)
            )

            Blocker.State.CHECKING, Blocker.State.INSTALLED -> message.hide()
        }
        messageShown = state == Blocker.State.INSTALLING || state == Blocker.State.FAILED
        paintBehindBars()
    }

    /**
     * What shows behind the bars, and around a full screen video. Android takes the color of the
     * three-button navigation bar from it.
     */
    private fun paintBehindBars() {
        window.setBackgroundDrawableResource(
            when {
                messageShown -> R.color.background
                fullScreen -> R.color.full_screen
                else -> R.color.bars
            }
        )
    }

    private fun showStrip() {
        findViewById<View>(R.id.update).showIf(updateWaits && !fullScreen)
    }

    /** The strip above the page, shown only when there is a newer release, out of full screen. */
    private fun showUpdate(state: UpdateState) {
        updateWaits = state != UpdateState.None
        showStrip()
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
}
