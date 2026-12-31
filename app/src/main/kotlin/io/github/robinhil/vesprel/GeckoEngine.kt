package io.github.robinhil.vesprel

import android.content.Context
import android.view.View
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate
import org.mozilla.geckoview.GeckoView

private const val HOME = "https://m.youtube.com/"

/** GeckoView: one runtime and one session, not private, so the sign-in cookies persist. */
class GeckoEngine(context: Context) : Engine {
    private val runtime = GeckoRuntime.create(context.applicationContext)
    private val session = GeckoSession()

    init {
        session.navigationDelegate = SameViewNavigation
        session.open(runtime)
        session.loadUri(HOME)
    }

    override fun createView(context: Context): View {
        // Only an attached view reports a change of theme, not the one of a recreated activity.
        runtime.configurationChanged(context.resources.configuration)
        return GeckoView(context).also {
            // White by default until the first paint.
            it.coverUntilFirstPaint(context.getColor(R.color.background))
            it.setSession(session)
        }
    }

    override fun releaseView(view: View) {
        (view as GeckoView).releaseSession()
    }
}

/** There is a single view: a link that asks for a new window opens in it. */
private object SameViewNavigation : NavigationDelegate {
    override fun onLoadRequest(
        session: GeckoSession,
        request: NavigationDelegate.LoadRequest
    ): GeckoResult<AllowOrDeny>? {
        if (request.target != NavigationDelegate.TARGET_WINDOW_NEW) return null
        session.loadUri(request.uri)
        return GeckoResult.deny()
    }
}
