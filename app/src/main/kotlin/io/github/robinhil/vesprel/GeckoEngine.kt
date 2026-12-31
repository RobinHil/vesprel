package io.github.robinhil.vesprel

import android.content.Context
import android.util.Log
import android.view.View
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController.PromptDelegate

private const val HOME = "https://m.youtube.com/"
private const val TAG = "Vesprel"

/** GeckoView: one runtime and one session, not private, so the sign-in cookies persist. */
class GeckoEngine(context: Context) : Engine {
    private val runtime = GeckoRuntime.create(context.applicationContext)
    private val session = GeckoSession()

    init {
        session.navigationDelegate = SameViewNavigation
        session.open(runtime)
    }

    override fun createView(context: Context): View {
        // Only an attached view reports a change of theme, not the one of a recreated activity.
        runtime.configurationChanged(context.resources.configuration)
        return GeckoView(context).also {
            // White by default until the first paint.
            it.coverUntilFirstPaint(context.getColor(R.color.bars))
            it.setSession(session)
        }
    }

    override fun releaseView(view: View) {
        (view as GeckoView).releaseSession()
    }

    override fun openHome() {
        session.loadUri(HOME)
    }

    override fun findExtension(id: String, answer: (Boolean?) -> Unit) {
        runtime.webExtensionController.list().accept(
            { extensions -> answer(extensions.orEmpty().any { it.id == id }) },
            { error ->
                Log.w(TAG, "Extensions cannot be listed", error)
                answer(null)
            }
        )
    }

    override fun installExtension(
        url: String,
        accept: (id: String) -> Boolean,
        done: (Boolean) -> Unit
    ) {
        val controller = runtime.webExtensionController
        // Without a delegate GeckoView refuses every installation.
        controller.promptDelegate = InstallPrompt(accept)
        controller.install(url).accept(
            { done(true) },
            { error ->
                Log.w(TAG, "Extension not installed", error)
                done(false)
            }
        )
    }
}

/** Grants what the extension asks for, and nothing for private browsing or data collection. */
private class InstallPrompt(private val accept: (id: String) -> Boolean) : PromptDelegate {
    override fun onInstallPromptRequest(
        extension: WebExtension,
        permissions: Array<String>,
        origins: Array<String>,
        dataCollectionPermissions: Array<String>
    ): GeckoResult<WebExtension.PermissionPromptResponse> = GeckoResult.fromValue(
        WebExtension.PermissionPromptResponse(accept(extension.id), false, false)
    )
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
