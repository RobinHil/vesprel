package io.github.robinhil.vesprel

import android.content.Context
import android.content.pm.ActivityInfo
import android.view.View

/** An installed extension, as the engine describes it. */
data class Extension(val version: String, val enabled: Boolean)

/**
 * What the page asks of the screen: to be full screen, and an [orientation] while it is, one of the
 * `ActivityInfo.SCREEN_ORIENTATION_*` values.
 */
data class ScreenRequest(
    val fullScreen: Boolean = false,
    val orientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
)

/**
 * The web engine as the activity sees it. It keeps the page for the whole process, whatever
 * happens to the views that show it.
 */
interface Engine {
    /** A new view showing the page. */
    fun createView(context: Context): View

    /** Detaches a view made by [createView], keeping the page. */
    fun releaseView(view: View)

    /** Requests the YouTube home page. */
    fun openHome()

    /** Requests [address], which another app asked to show. */
    fun open(address: String)

    /** Loads the current page again. */
    fun reload()

    /**
     * Tells [observer] at once whether there is a previous page to go back to, then every change.
     */
    fun observeCanGoBack(observer: (Boolean) -> Unit)

    /** Does nothing when another observer took the place of [observer]. */
    fun stopObservingCanGoBack(observer: (Boolean) -> Unit)

    /** Goes to the previous page. */
    fun goBack()

    /** Tells [observer] at once what the page asks of the screen, then every change. */
    fun observeScreen(observer: (ScreenRequest) -> Unit)

    /** Does nothing when another observer took the place of [observer]. */
    fun stopObservingScreen(observer: (ScreenRequest) -> Unit)

    /** Asks the page to leave full screen. */
    fun exitFullScreen()

    /**
     * Answers the extension [id], or null when it is not installed. The answer is a failure when
     * the engine cannot tell.
     */
    fun findExtension(id: String, answer: (Result<Extension?>) -> Unit)

    /**
     * Installs the signed extension served at [url] and answers it, or null on failure. The
     * engine asks [accept] before installing an extension, with its id.
     */
    fun installExtension(url: String, accept: (id: String) -> Boolean, done: (Extension?) -> Unit)

    /**
     * Updates the extension [id] and answers its new state, or null when nothing changed, a
     * failure included. The engine asks [accept] when an update needs new permissions.
     */
    fun updateExtension(id: String, accept: (id: String) -> Boolean, done: (Extension?) -> Unit)

    /** Turns the extension [id] on or off and answers its new state, or null on failure. */
    fun setExtensionEnabled(id: String, enabled: Boolean, done: (Extension?) -> Unit)
}
