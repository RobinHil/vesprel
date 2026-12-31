package io.github.robinhil.vesprel

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import ru.solrudev.ackpine.DisposableSubscriptionContainer
import ru.solrudev.ackpine.installer.InstallFailure
import ru.solrudev.ackpine.installer.PackageInstaller
import ru.solrudev.ackpine.installer.parameters.InstallParameters
import ru.solrudev.ackpine.session.Session
import ru.solrudev.ackpine.session.parameters.Confirmation

private const val TAG = "Vesprel"

/** How an installation ends, when the app is still running to hear it. */
enum class InstallResult { INSTALLED, DECLINED, FAILED }

/** Hands an APK to Android, which asks the user to confirm before it replaces the app (D006). */
interface Installer {
    /**
     * Installs [apk]. Calls, later and on the main thread, [committed] once Android holds its own
     * copy and is asked to confirm, then [answer] once. An update of the app itself that succeeds
     * usually stops the app before it answers.
     */
    fun install(apk: File, committed: () -> Unit, answer: (InstallResult) -> Unit)
}

/**
 * Android's package installer, through Ackpine (D015). Ackpine also asks for the permission to
 * install apps, and goes on once it is given.
 */
class AckpineInstaller(private val context: Context) : Installer {
    private var previous: Session<InstallFailure>? = null

    override fun install(apk: File, committed: () -> Unit, answer: (InstallResult) -> Unit) {
        // An installation whose confirmation was left keeps its copy of the APK in Android until it
        // is cancelled. Cancelling one that ended does nothing.
        previous?.cancel()
        val session = PackageInstaller.getInstance(context).createSession(installParameters(apk))
        previous = session
        val subscriptions = DisposableSubscriptionContainer()
        session.addStateListener(subscriptions) { _, state ->
            if (state == Session.State.Committed) committed()
        }
        Session.TerminalStateListener.bind(session, subscriptions)
            .addOnSuccessListener { answer(InstallResult.INSTALLED) }
            .addOnCancelListener { answer(InstallResult.DECLINED) }
            .addOnFailureListener { _, failure ->
                Log.w(TAG, "Update not installed: $failure")
                answer(resultOf(failure))
            }
    }
}

/** Android's confirmation at once, not behind a notification. */
internal fun installParameters(apk: File) = InstallParameters.Builder(Uri.fromFile(apk))
    .setConfirmation(Confirmation.IMMEDIATE)
    .build()

/** Ackpine reports a refusal, of the confirmation or of the permission, as an abort. */
internal fun resultOf(failure: InstallFailure) = when (failure) {
    is InstallFailure.Aborted -> InstallResult.DECLINED
    else -> InstallResult.FAILED
}
