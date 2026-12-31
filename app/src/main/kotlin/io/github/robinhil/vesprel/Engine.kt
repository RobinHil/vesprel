package io.github.robinhil.vesprel

import android.content.Context
import android.view.View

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

    /** Answers whether the extension [id] is installed, or null when the engine cannot tell. */
    fun findExtension(id: String, answer: (Boolean?) -> Unit)

    /**
     * Installs the signed extension served at [url] and answers whether it succeeded. The
     * engine asks [accept] before installing an extension, with its id.
     */
    fun installExtension(url: String, accept: (id: String) -> Boolean, done: (Boolean) -> Unit)
}
