package io.github.robinhil.vesprel

import android.app.Application
import android.content.pm.PackageManager

open class VesprelApp : Application() {
    // Lazy: GeckoView's child processes create this class too, and must not start an engine.
    open val engine: Engine by lazy { GeckoEngine(this) }

    open val releases: ReleaseFeed = GitHubFeed()

    // Lazy: an application has no cache directory before Android has set it up.
    open val apks: ApkStore by lazy { CacheApkStore(this) }

    open val installer: Installer by lazy { AckpineInstaller(this) }

    /** Another package for uBlock Origin, read once, when [blocker] is created. */
    var blockerUrl: String? = null

    /** Lives as long as the engine: an installation goes on when the activity is recreated. */
    val blocker by lazy { Blocker(engine, blockerUrl) }

    /** Lives as long as the process: GitHub is asked once per launch. */
    val updater by lazy {
        val info = packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        Updater(releases, info.versionName.orEmpty(), apks, installer)
    }
}
