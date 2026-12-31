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
}
