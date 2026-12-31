package io.github.robinhil.vesprel

import android.content.Context
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.View
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.ContentDelegate
import org.mozilla.geckoview.GeckoSession.NavigationDelegate
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.OrientationController.OrientationDelegate
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController.EnableSource
import org.mozilla.geckoview.WebExtensionController.PromptDelegate

private const val HOME = "https://m.youtube.com/"
private const val TAG = "Vesprel"

/** GeckoView: one runtime and one session, not private, so the sign-in cookies persist. */
class GeckoEngine(context: Context) : Engine {
    private val runtime = GeckoRuntime.create(context.applicationContext)
    private val session = GeckoSession()
    private val navigation = Navigation(context.applicationContext::openInBrowser)
    private val screen = PageScreen()

    init {
        session.navigationDelegate = navigation
        session.contentDelegate = screen
        runtime.orientationController.delegate = screen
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

    override fun open(address: String) {
        session.load(
            GeckoSession.Loader().uri(address).flags(GeckoSession.LOAD_FLAGS_EXTERNAL)
        )
    }

    override fun reload() {
        session.reload()
    }

    override fun observeCanGoBack(observer: (Boolean) -> Unit) {
        navigation.canGoBack.observe(observer)
    }

    override fun stopObservingCanGoBack(observer: (Boolean) -> Unit) {
        navigation.canGoBack.stopObserving(observer)
    }

    override fun goBack() {
        session.goBack()
    }

    override fun observeScreen(observer: (ScreenRequest) -> Unit) {
        screen.request.observe(observer)
    }

    override fun stopObservingScreen(observer: (ScreenRequest) -> Unit) {
        screen.request.stopObserving(observer)
    }

    override fun exitFullScreen() {
        session.exitFullScreen()
    }

    override fun findExtension(id: String, answer: (Result<Extension?>) -> Unit) {
        find(id).accept(
            { extension -> answer(Result.success(extension?.state())) },
            { error ->
                Log.w(TAG, "Extensions cannot be listed", error)
                answer(Result.failure(checkNotNull(error)))
            }
        )
    }

    override fun installExtension(
        url: String,
        accept: (id: String) -> Boolean,
        done: (Extension?) -> Unit
    ) {
        val controller = runtime.webExtensionController
        // Without a delegate GeckoView refuses every installation.
        controller.promptDelegate = Prompts(accept)
        controller.install(url).accept(
            { extension -> done(extension?.state()) },
            { error ->
                Log.w(TAG, "Extension not installed", error)
                done(null)
            }
        )
    }

    override fun updateExtension(
        id: String,
        accept: (id: String) -> Boolean,
        done: (Extension?) -> Unit
    ) {
        val controller = runtime.webExtensionController
        controller.promptDelegate = Prompts(accept)
        find(id)
            .then { extension ->
                if (extension == null) {
                    GeckoResult.fromValue(null)
                } else {
                    controller.update(extension)
                }
            }
            .accept(
                // Null when there is no newer version.
                { updated -> done(updated?.state()) },
                { error ->
                    Log.w(TAG, "Extension not updated", error)
                    done(null)
                }
            )
    }

    override fun setExtensionEnabled(id: String, enabled: Boolean, done: (Extension?) -> Unit) {
        val controller = runtime.webExtensionController
        find(id)
            .then { extension ->
                when {
                    extension == null -> GeckoResult.fromValue(null)
                    enabled -> controller.enable(extension, EnableSource.USER)
                    else -> controller.disable(extension, EnableSource.USER)
                }
            }
            .accept(
                { changed -> done(changed?.state()) },
                { error ->
                    Log.w(TAG, "Extension not switched", error)
                    done(null)
                }
            )
    }

    private fun find(id: String): GeckoResult<WebExtension?> =
        runtime.webExtensionController.list().then { extensions ->
            GeckoResult.fromValue(extensions.orEmpty().find { it.id == id })
        }
}

private fun WebExtension.state() = Extension(metaData.version, metaData.enabled)

/** Grants what the extension asks for, and nothing for private browsing or data collection. */
private class Prompts(private val accept: (id: String) -> Boolean) : PromptDelegate {
    override fun onInstallPromptRequest(
        extension: WebExtension,
        permissions: Array<String>,
        origins: Array<String>,
        dataCollectionPermissions: Array<String>
    ): GeckoResult<WebExtension.PermissionPromptResponse> = GeckoResult.fromValue(
        WebExtension.PermissionPromptResponse(accept(extension.id), false, false)
    )

    override fun onUpdatePrompt(
        extension: WebExtension,
        newPermissions: Array<String>,
        newOrigins: Array<String>,
        newDataCollectionPermissions: Array<String>
    ): GeckoResult<AllowOrDeny> = GeckoResult.fromValue(
        if (accept(extension.id)) AllowOrDeny.ALLOW else AllowOrDeny.DENY
    )
}

/**
 * There is a single view: a link that asks for a new window opens in it. A page of another site
 * goes to [openInBrowser] instead (D020); what a page loads inside itself is left to the engine.
 * Keeps whether there is a previous page: the engine does not tell it again to an activity that
 * comes later.
 */
internal class Navigation(private val openInBrowser: (String) -> Unit) : NavigationDelegate {
    val canGoBack = Observed(false)

    override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
        this.canGoBack.value = canGoBack
    }

    /** Asked for each page the view is about to load, server redirects included. */
    override fun onLoadRequest(
        session: GeckoSession,
        request: NavigationDelegate.LoadRequest
    ): GeckoResult<AllowOrDeny>? {
        val external = browserAddress(request.uri)
        if (external != null) {
            // Refusing a server redirect alone leaves its answer on screen, "Moved Temporarily":
            // stopping the load keeps the previous page.
            if (request.isRedirect) session.stop()
            openInBrowser(external)
            return GeckoResult.deny()
        }
        if (request.target != NavigationDelegate.TARGET_WINDOW_NEW) return null
        // The page chose the address: loadUri would load it as typed by the user.
        session.load(GeckoSession.Loader().uri(request.uri).referrer(session))
        return GeckoResult.deny()
    }
}

/**
 * Keeps what the page asks of the screen, for the activity on it. Leaving full screen forgets the
 * orientation, so that the next one does not inherit it.
 */
internal class PageScreen :
    ContentDelegate,
    OrientationDelegate {
    val request = Observed(ScreenRequest())

    override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
        request.value =
            if (fullScreen) request.value.copy(fullScreen = true) else ScreenRequest()
    }

    /** Without an answer the engine refuses the lock. */
    override fun onOrientationLock(orientation: Int): GeckoResult<AllowOrDeny> {
        request.value = request.value.copy(orientation = orientation)
        return GeckoResult.allow()
    }

    override fun onOrientationUnlock() {
        request.value =
            request.value.copy(orientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }
}
