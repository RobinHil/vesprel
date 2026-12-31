package io.github.robinhil.vesprel

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Insets
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedCallback
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import org.xmlpull.v1.XmlPullParser

private const val ANDROID = "http://schemas.android.com/apk/res/android"
private const val VIDEO = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
private val FULL_SCREEN = ScreenRequest(fullScreen = true)

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    private val engine get() = (RuntimeEnvironment.getApplication() as TestApp).engine
    private val releases get() = (RuntimeEnvironment.getApplication() as TestApp).releases
    private val apks get() = (RuntimeEnvironment.getApplication() as TestApp).apks
    private val installer get() = (RuntimeEnvironment.getApplication() as TestApp).installer

    /** The phone enables the back callbacks for this target, Robolectric does not. */
    @Before
    fun enableBackCallbacks() {
        ReflectionHelpers.callInstanceMethod<Unit>(
            RuntimeEnvironment.getApplication().applicationInfo,
            "setEnableOnBackInvokedCallback",
            ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, true)
        )
    }

    @Test
    fun `the page is all the activity shows`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val page = controller.setup().get().findViewById<ViewGroup>(R.id.page)

            assertEquals(1, page.childCount)
            assertSame(engine.created.single(), page.getChildAt(0))
        }
    }

    @Test
    fun `password managers are shown the page`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()

            assertTrue(engine.created.single().isImportantForAutofill)
        }
    }

    @Test
    fun `the app may ask for a passkey in the name of a website`() {
        val app = RuntimeEnvironment.getApplication()
        val asked = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()
            .toList()

        assertTrue("android.permission.CREDENTIAL_MANAGER_SET_ORIGIN" in asked)
        assertTrue("android.permission.CREDENTIAL_MANAGER_QUERY_CANDIDATE_CREDENTIALS" in asked)
    }

    @Test
    fun `the page stays between the system bars`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val browser = controller.setup().get().findViewById<View>(R.id.browser)

            browser.dispatchApplyWindowInsets(insets(keyboard = 0))

            assertEquals(listOf(0, 100, 0, 50), browser.padding())
        }
    }

    @Test
    fun `the page ends above the keyboard`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val browser = controller.setup().get().findViewById<View>(R.id.browser)

            browser.dispatchApplyWindowInsets(insets(keyboard = 900))

            assertEquals(listOf(0, 100, 0, 900), browser.padding())
        }
    }

    @Test
    fun `in landscape the page leaves the camera hole and the side buttons clear`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val browser = controller.setup().get().findViewById<View>(R.id.browser)

            browser.dispatchApplyWindowInsets(
                WindowInsets.Builder()
                    .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 100, 0, 0))
                    .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 150, 0))
                    .setInsets(WindowInsets.Type.displayCutout(), Insets.of(130, 0, 0, 0))
                    .build()
            )

            assertEquals(listOf(130, 100, 150, 0), browser.padding())
        }
    }

    @Test
    fun `a rotation keeps the activity and its page`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val activity = controller.setup().get()

            RuntimeEnvironment.setQualifiers("+land")
            controller.configurationChange()

            assertSame(activity, controller.get())
            assertEquals(1, engine.created.size)
        }
    }

    @Test
    fun `a change of theme hands the page over to the new activity`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertEquals(2, engine.created.size)
            assertEquals(listOf(engine.created.first()), engine.released)
        }
    }

    @Test
    fun `the back gesture goes to the previous page`() {
        withActivity { activity ->
            engine.tellCanGoBack(true)

            activity.makeBackGesture()

            assertEquals(1, engine.backs)
            assertFalse(activity.isFinishing)
        }
    }

    @Test
    fun `on the first page the back gesture is left to Android`() {
        withActivity { activity ->
            engine.tellCanGoBack(true)
            engine.tellCanGoBack(false)

            activity.makeBackGesture()

            assertEquals(0, engine.backs)
        }
    }

    @Test
    fun `a new activity still goes back through the pages opened before it`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.tellCanGoBack(true)

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()
            controller.visible()
            controller.get().makeBackGesture()

            assertEquals(1, engine.backs)
        }
    }

    @Test
    fun `a destroyed activity is told nothing more`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val activity = controller.setup().get()
            controller.pause().stop().destroy()

            engine.answerSearch(null)

            assertFalse(activity.shows(R.id.message))
            assertTrue(engine.backObservers.isEmpty())
            assertTrue(engine.screenObservers.isEmpty())
        }
    }

    @Test
    fun `the bars have the color of the YouTube page in both themes`() {
        assertEquals(Color.WHITE, barsColor())

        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(Color.rgb(15, 15, 15), barsColor())
    }

    @Test
    fun `the bar icons are dark in the light theme and light in the dark one`() {
        assertEquals(listOf(true, true), darkBarIcons())

        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(listOf(false, false), darkBarIcons())
    }

    @Test
    fun `the splash shows the logo on the background in both themes`() {
        assertSplash()

        RuntimeEnvironment.setQualifiers("+night")
        assertSplash()
    }

    @Test
    fun `no message is shown while the engine is asked`() {
        withActivity { activity ->
            assertFalse(activity.shows(R.id.message))
        }
    }

    @Test
    fun `a missing uBlock Origin shows the installation`() {
        withActivity { activity ->
            engine.answerSearch(null)

            assertTrue(activity.shows(R.id.spinner))
            assertFalse(activity.shows(R.id.message_button))
            assertEquals("Installing the ad blocker", activity.text(R.id.message_title))
            assertEquals(
                "Vesprel is downloading uBlock Origin from Mozilla. This happens only once.",
                activity.text(R.id.message_text)
            )
        }
    }

    @Test
    fun `a failed installation offers to try again`() {
        withActivity { activity ->
            engine.answerSearch(null)
            engine.endInstallation(null)

            assertTrue(activity.shows(R.id.message_button))
            assertFalse(activity.shows(R.id.spinner))
            assertEquals("The ad blocker could not be installed", activity.text(R.id.message_title))
            assertEquals(
                "Check your Internet connection, then try again.",
                activity.text(R.id.message_text)
            )

            activity.findViewById<Button>(R.id.message_button).performClick()

            assertEquals("Installing the ad blocker", activity.text(R.id.message_title))
            assertTrue(activity.shows(R.id.spinner))
            assertFalse(activity.shows(R.id.message_button))
            engine.answerSearch(null)
            assertEquals(2, engine.installations.size)
        }
    }

    @Test
    fun `the page takes the place of the message once uBlock Origin is installed`() {
        withActivity { activity ->
            engine.answerSearch(null)
            engine.endInstallation(UBLOCK)

            assertFalse(activity.shows(R.id.message))
            assertEquals(Color.WHITE, activity.barsColor())
        }
    }

    @Test
    fun `the message screen paints the bars with its own color`() {
        withActivity { activity ->
            engine.answerSearch(null)

            assertEquals(activity.getColor(R.color.background), activity.barsColor())
        }
    }

    @Test
    fun `an installation goes on when the theme changes`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.answerSearch(null)

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertTrue(controller.get().shows(R.id.spinner))
            assertEquals(1, engine.installations.size)
            engine.endInstallation(UBLOCK)
            assertFalse(controller.get().shows(R.id.message))
        }
    }

    @Test
    @Config(qualifiers = "fr")
    fun `the messages are in French on a French phone`() {
        withActivity { activity ->
            engine.answerSearch(null)
            assertEquals("Installation du bloqueur", activity.text(R.id.message_title))

            engine.endInstallation(null)
            assertEquals("Le bloqueur n'a pas pu être installé", activity.text(R.id.message_title))
            assertEquals("Réessayer", activity.text(R.id.message_button))
        }
    }

    @Test
    fun `a message screen scrolls to its button when its content no longer fits`() {
        RuntimeEnvironment.setQualifiers("+w640dp-h320dp-land")
        RuntimeEnvironment.setFontScale(2f)
        withActivity { activity ->
            engine.answerSearch(null)
            engine.endInstallation(null)
            shadowOf(Looper.getMainLooper()).idle()

            val screen = activity.findViewById<ScrollView>(R.id.message)
            val button = activity.findViewById<View>(R.id.message_button)
            assertTrue(screen.canScrollVertically(1))

            screen.scrollTo(0, screen.getChildAt(0).height - screen.height)

            val shown = Rect()
            assertTrue(button.getLocalVisibleRect(shown))
            assertEquals(button.height, shown.height())
        }
    }

    /** The list Android's settings offer: LocaleConfig answers nothing under Robolectric. */
    @Test
    fun `Vesprel declares English and French as its languages`() {
        val xml = RuntimeEnvironment.getApplication().resources
            .getXml(R.xml._generated_res_locale_config)

        val declared = buildList {
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale") {
                    add(xml.getAttributeValue(ANDROID, "name"))
                }
            }
        }

        assertEquals(listOf("en", "fr"), declared)
    }

    @Test
    fun `a newer release is told above the page`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))

            assertTrue(activity.shows(R.id.update))
            assertEquals("Version 999.0.0", activity.text(R.id.update_version))
            val browser = activity.findViewById<ViewGroup>(R.id.browser)
            assertEquals(
                listOf(R.id.update, R.id.page),
                (0 until browser.childCount).map { browser.getChildAt(it).id }
            )
        }
    }

    @Test
    fun `the strip pushes the page down`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))
            shadowOf(Looper.getMainLooper()).idle()

            val strip = activity.findViewById<View>(R.id.update)
            assertTrue(strip.height > 0)
            assertEquals(strip.bottom, activity.findViewById<View>(R.id.page).top)
        }
    }

    @Test
    fun `nothing is shown without a newer release`() {
        withActivity { activity ->
            assertFalse(activity.shows(R.id.update))

            releases.answer(null)

            assertFalse(activity.shows(R.id.update))
        }
    }

    @Test
    fun `the page does not wait for GitHub`() {
        withActivity {
            engine.answerSearch(UBLOCK)

            assertEquals(1, releases.requests)
            assertEquals(1, engine.homeRequests)
        }
    }

    @Test
    fun `a new activity shows the update without asking GitHub again`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            releases.answer(releaseJson("v999.0.0"))

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertTrue(controller.get().shows(R.id.update))
            assertEquals(1, releases.requests)
        }
    }

    @Test
    fun `an activity that replaced another one is still told of the update`() {
        withReplacingActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))

            assertTrue(activity.shows(R.id.update))
        }
    }

    @Test
    fun `an activity that replaced another one is still told of the ad blocker`() {
        withReplacingActivity { activity ->
            engine.answerSearch(null)

            assertTrue(activity.shows(R.id.spinner))
        }
    }

    @Test
    fun `an activity that replaced another one still goes back through the pages`() {
        withReplacingActivity { activity ->
            engine.tellCanGoBack(true)

            activity.makeBackGesture()

            assertEquals(1, engine.backs)
            assertFalse(activity.isFinishing)
        }
    }

    @Test
    @Config(qualifiers = "fr")
    fun `the strip is in French on a French phone`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))

            assertEquals("Mise à jour disponible", activity.text(R.id.update_title))
            assertEquals("Mettre à jour", activity.text(R.id.update_button))

            activity.findViewById<Button>(R.id.update_button).performClick()
            assertEquals("Téléchargement", activity.text(R.id.update_title))

            apks.end(null)
            assertEquals("Mise à jour échouée", activity.text(R.id.update_title))
        }
    }

    @Test
    fun `Update downloads the release, and the strip says so until it is ready`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))
            assertEquals("Update available", activity.text(R.id.update_title))
            assertTrue(activity.shows(R.id.update_button))

            activity.findViewById<Button>(R.id.update_button).performClick()

            assertEquals(listOf("999.0.0"), apks.fetched.map { it.version })
            assertEquals("Downloading", activity.text(R.id.update_title))
            assertFalse(activity.shows(R.id.update_button))
            assertFalse(activity.shows(R.id.update_version))

            apks.end(File("vesprel.apk"))

            assertEquals("Downloading", activity.text(R.id.update_title))
            assertFalse(activity.shows(R.id.update_button))
        }
    }

    @Test
    fun `a refused download says that the update failed, above the page`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))
            activity.findViewById<Button>(R.id.update_button).performClick()

            apks.end(null)

            assertTrue(activity.shows(R.id.update))
            assertEquals("Update failed", activity.text(R.id.update_title))
            assertFalse(activity.shows(R.id.update_button))
            assertFalse(activity.shows(R.id.update_version))
        }
    }

    @Test
    fun `a download goes on when the theme changes`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            releases.answer(releaseJson("v999.0.0"))
            controller.get().findViewById<Button>(R.id.update_button).performClick()

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertEquals("Downloading", controller.get().text(R.id.update_title))
            apks.end(null)
            assertEquals("Update failed", controller.get().text(R.id.update_title))
            assertEquals(1, apks.fetched.size)
        }
    }

    @Test
    fun `the downloaded release is handed to Android`() {
        withActivity { activity ->
            activity.startUpdate()

            assertEquals(listOf(File("vesprel.apk")), installer.installations.map { it.apk })
        }
    }

    @Test
    fun `a declined update is offered again`() {
        withActivity { activity ->
            activity.startUpdate()

            installer.installations.single().end(InstallResult.DECLINED)

            assertEquals("Update available", activity.text(R.id.update_title))
            assertTrue(activity.shows(R.id.update_button))
        }
    }

    @Test
    fun `a failed installation says that the update failed`() {
        withActivity { activity ->
            activity.startUpdate()

            installer.installations.single().end(InstallResult.FAILED)

            assertEquals("Update failed", activity.text(R.id.update_title))
        }
    }

    @Test
    fun `the strip leaves once the update is installed`() {
        withActivity { activity ->
            activity.startUpdate()

            installer.installations.single().end(InstallResult.INSTALLED)

            assertFalse(activity.shows(R.id.update))
        }
    }

    @Test
    fun `a download that ends out of sight is installed once Vesprel is back`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            releases.answer(releaseJson("v999.0.0"))
            controller.get().findViewById<Button>(R.id.update_button).performClick()
            controller.pause().stop()

            apks.end(File("vesprel.apk"))
            assertEquals(0, installer.installations.size)

            controller.restart().start().resume()
            assertEquals(1, installer.installations.size)
        }
    }

    @Test
    fun `an update being installed stays so when the theme changes`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            controller.get().startUpdate()
            installer.installations.single().commit()

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertEquals("Downloading", controller.get().text(R.id.update_title))
            assertEquals(1, installer.installations.size)
        }
    }

    @Test
    fun `opening Vesprel again over the confirmation offers the update again`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            controller.get().startUpdate()
            installer.installations.single().commit()

            controller.newIntent(Intent(Intent.ACTION_MAIN))

            assertEquals("Update available", controller.get().text(R.id.update_title))
        }
    }

    @Test
    fun `a task cleared under the confirmation offers the update again`() {
        val first = Robolectric.buildActivity(MainActivity::class.java).setup()
        first.get().startUpdate()
        installer.installations.single().commit()
        first.pause().stop().destroy()

        withActivity { activity ->
            assertEquals("Update available", activity.text(R.id.update_title))
        }
    }

    @Test
    fun `the app may install an update, without what the installer library has no use for`() {
        val app = RuntimeEnvironment.getApplication()
        val asked = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()
            .toList()

        assertTrue("android.permission.REQUEST_INSTALL_PACKAGES" in asked)
        listOf(
            "ENFORCE_UPDATE_OWNERSHIP",
            "READ_EXTERNAL_STORAGE",
            "REQUEST_DELETE_PACKAGES",
            "UPDATE_PACKAGES_WITHOUT_USER_ACTION",
            "WRITE_EXTERNAL_STORAGE"
        ).forEach { assertFalse(it, "android.permission.$it" in asked) }
    }

    @Test
    fun `Android offers Vesprel for the links of YouTube only`() {
        listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be").forEach { host ->
            listOf("http", "https").forEach { scheme ->
                val address = "$scheme://$host/dQw4w9WgXcQ"
                assertEquals(address, listOf(MainActivity::class.java.name), handlers(address))
            }
        }
        listOf(
            "https://music.youtube.com/",
            "https://youtube.com.example.org/",
            "https://accounts.google.com/",
            "ftp://youtube.com/",
            "vnd.youtube:dQw4w9WgXcQ"
        ).forEach { assertEquals(it, emptyList<String>(), handlers(it)) }
    }

    @Test
    fun `there is never a second copy of the app`() {
        val app = RuntimeEnvironment.getApplication()
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong())
        val activity = app.packageManager.getPackageInfo(app.packageName, flags).activities
            .orEmpty()
            .single { it.name == MainActivity::class.java.name }

        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, activity.launchMode)
    }

    @Test
    fun `a link that starts Vesprel opens in place of the home page`() {
        withActivity(link("http://youtu.be/abc")) {
            assertEquals(emptyList<String>(), engine.opened)

            engine.answerSearch(UBLOCK)

            assertEquals(listOf("https://youtu.be/abc"), engine.opened)
            assertEquals(0, engine.homeRequests)
        }
    }

    @Test
    fun `a link that starts the first launch opens once uBlock Origin is installed`() {
        withActivity(link(VIDEO)) { activity ->
            engine.answerSearch(null)
            assertTrue(activity.shows(R.id.spinner))
            assertEquals(emptyList<String>(), engine.opened)

            engine.endInstallation(UBLOCK)

            assertEquals(listOf(VIDEO), engine.opened)
            assertEquals(0, engine.homeRequests)
        }
    }

    @Test
    fun `a link that arrives while Vesprel is open goes to the same page view`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.answerSearch(UBLOCK)

            controller.newIntent(link(VIDEO))

            assertEquals(listOf(VIDEO), engine.opened)
            assertEquals(1, engine.created.size)
        }
    }

    @Test
    fun `a refused link leaves the current page`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.answerSearch(UBLOCK)

            controller.newIntent(link("https://example.org/"))
            controller.newIntent(link("javascript:alert(1)"))
            controller.newIntent(Intent(Intent.ACTION_VIEW))

            assertEquals(emptyList<String>(), engine.opened)
            assertEquals(1, engine.homeRequests)
        }
    }

    @Test
    fun `a refused link that starts Vesprel leaves it to the home page`() {
        withActivity(link("https://youtube.com@example.org/")) {
            engine.answerSearch(UBLOCK)

            assertEquals(emptyList<String>(), engine.opened)
            assertEquals(1, engine.homeRequests)
        }
    }

    @Test
    fun `an address that comes without asking to show it is ignored`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.answerSearch(UBLOCK)

            controller.newIntent(Intent(Intent.ACTION_MAIN, Uri.parse(VIDEO)))
            controller.newIntent(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, VIDEO))

            assertEquals(emptyList<String>(), engine.opened)
        }
    }

    @Test
    fun `a new activity for the same link does not open it again`() {
        Robolectric.buildActivity(MainActivity::class.java, link(VIDEO)).use { controller ->
            controller.setup()
            engine.answerSearch(UBLOCK)

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertEquals(listOf(VIDEO), engine.opened)
        }
    }

    @Test
    fun `a link followed before is not opened again from the recent apps`() {
        val again = link(VIDEO).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        withActivity(again) {
            engine.answerSearch(UBLOCK)

            assertEquals(emptyList<String>(), engine.opened)
            assertEquals(1, engine.homeRequests)
        }
    }

    @Test
    fun `a link that restarts the task opens in the new activity`() {
        val previous = Robolectric.buildActivity(MainActivity::class.java).setup()
        engine.answerSearch(UBLOCK)

        Robolectric.buildActivity(MainActivity::class.java, link(VIDEO)).use { next ->
            next.setup()
            previous.pause().stop().destroy()
            engine.tellCanGoBack(true)
            next.get().makeBackGesture()

            assertEquals(listOf(VIDEO), engine.opened)
            assertEquals(1, engine.backs)
        }
    }

    @Test
    fun `full screen hides the system bars, and leaving it brings them back`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            assertFalse(activity.showsSystemBars())

            engine.tellScreen(ScreenRequest())
            assertTrue(activity.showsSystemBars())
        }
    }

    @Test
    fun `bars swiped back over a full screen video leave at the next touch`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            activity.window.insetsController!!.show(WindowInsets.Type.systemBars())

            activity.onUserInteraction()

            assertFalse(activity.showsSystemBars())
        }
    }

    @Test
    fun `over a full screen video the bar icons are light, in the light theme too`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            assertFalse(activity.hasDarkBarIcons())

            engine.tellScreen(ScreenRequest())
            assertTrue(activity.hasDarkBarIcons())
        }
        RuntimeEnvironment.setQualifiers("+night")
        withActivity { activity -> assertFalse(activity.hasDarkBarIcons()) }
    }

    @Test
    fun `a full screen video sits on black, in the light theme too`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            assertEquals(Color.BLACK, activity.barsColor())

            engine.tellScreen(ScreenRequest())
            assertEquals(Color.WHITE, activity.barsColor())
        }
    }

    @Test
    fun `a full screen video stays centered, clear of the camera hole`() {
        withActivity { activity ->
            val browser = activity.findViewById<View>(R.id.browser)
            val landscape = WindowInsets.Builder()
                .setInsets(WindowInsets.Type.displayCutout(), Insets.of(130, 0, 0, 0))
                .build()

            engine.tellScreen(FULL_SCREEN)
            browser.dispatchApplyWindowInsets(landscape)
            assertEquals(listOf(130, 0, 130, 0), browser.padding())

            engine.tellScreen(ScreenRequest())
            browser.dispatchApplyWindowInsets(insets(keyboard = 0))
            assertEquals(listOf(0, 100, 0, 50), browser.padding())
        }
    }

    @Test
    fun `full screen hides the strip, and it comes back with the page`() {
        withActivity { activity ->
            releases.answer(releaseJson("v999.0.0"))

            engine.tellScreen(FULL_SCREEN)
            assertFalse(activity.shows(R.id.update))

            engine.tellScreen(ScreenRequest())
            assertTrue(activity.shows(R.id.update))
        }
    }

    @Test
    fun `an update found during full screen is told once it ends`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)

            releases.answer(releaseJson("v999.0.0"))
            assertFalse(activity.shows(R.id.update))

            engine.tellScreen(ScreenRequest())
            assertTrue(activity.shows(R.id.update))
        }
    }

    @Test
    fun `the screen turns as the player asks, and back when full screen ends`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)

            engine.tellScreen(
                ScreenRequest(true, ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            )
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                activity.requestedOrientation
            )

            engine.tellScreen(ScreenRequest())
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
        }
    }

    @Test
    fun `the screen does not turn outside full screen`() {
        withActivity { activity ->
            engine.tellScreen(
                ScreenRequest(false, ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            )

            assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
        }
    }

    @Test
    fun `the back gesture leaves full screen without changing page, then works as before`() {
        withActivity { activity ->
            engine.tellCanGoBack(true)
            engine.tellScreen(FULL_SCREEN)

            activity.makeBackGesture()
            assertEquals(1, engine.fullScreenExits)
            assertEquals(0, engine.backs)

            engine.tellScreen(ScreenRequest())
            activity.makeBackGesture()
            assertEquals(1, engine.fullScreenExits)
            assertEquals(1, engine.backs)
        }
    }

    @Test
    fun `a page opened during full screen does not take the back gesture from it`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)
            engine.tellCanGoBack(true)

            activity.makeBackGesture()

            assertEquals(1, engine.fullScreenExits)
            assertEquals(0, engine.backs)
        }
    }

    @Test
    fun `on the first page the back gesture still leaves full screen`() {
        withActivity { activity ->
            engine.tellScreen(FULL_SCREEN)

            activity.makeBackGesture()

            assertEquals(1, engine.fullScreenExits)
            assertFalse(activity.isFinishing)
        }
    }

    @Test
    fun `a new activity is full screen like the one it replaces`() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            engine.tellScreen(FULL_SCREEN)

            RuntimeEnvironment.setQualifiers("+night")
            controller.configurationChange()

            assertFalse(controller.get().showsSystemBars())
            assertEquals(Color.BLACK, controller.get().barsColor())
        }
    }

    @Test
    fun `an activity that replaced another one is still told of full screen`() {
        withReplacingActivity { activity ->
            engine.tellScreen(FULL_SCREEN)

            assertFalse(activity.showsSystemBars())
        }
    }

    /** GeckoView takes this permission to keep the screen on while a video plays. */
    @Test
    fun `the screen may stay on while a video plays`() {
        val app = RuntimeEnvironment.getApplication()
        val asked = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()

        assertTrue("android.permission.WAKE_LOCK" in asked)
    }

    /** The activities Android would offer for a link tapped in another app. */
    private fun handlers(address: String): List<String> {
        val app = RuntimeEnvironment.getApplication()
        val tapped = Intent(Intent.ACTION_VIEW, Uri.parse(address))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addCategory(Intent.CATEGORY_DEFAULT)
            .setPackage(app.packageName)
        return app.packageManager
            .queryIntentActivities(tapped, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.name }
    }

    private fun link(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))

    private fun Activity.startUpdate() {
        releases.answer(releaseJson("v999.0.0"))
        findViewById<Button>(R.id.update_button).performClick()
        apks.end(File("vesprel.apk"))
    }

    /**
     * What Android does on a back gesture: it calls the callback on top of those of the window,
     * its own one when the app registered none. Nothing public sends the gesture in a test.
     */
    private fun Activity.makeBackGesture() {
        ReflectionHelpers.callInstanceMethod<OnBackInvokedCallback>(
            checkNotNull(window.decorView.findOnBackInvokedDispatcher()),
            "getTopCallback"
        ).onBackInvoked()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun withActivity(intent: Intent? = null, test: (MainActivity) -> Unit) =
        Robolectric.buildActivity(MainActivity::class.java, intent).use { test(it.setup().get()) }

    /** Android may create the next activity before it destroys the previous one. */
    private fun withReplacingActivity(test: (MainActivity) -> Unit) {
        val previous = Robolectric.buildActivity(MainActivity::class.java).setup()
        Robolectric.buildActivity(MainActivity::class.java).use { next ->
            next.setup()
            previous.pause().stop().destroy()
            test(next.get())
        }
    }

    private fun Activity.shows(id: Int): Boolean {
        val view = findViewById<View>(id)
        return generateSequence(view) { it.parent as? View }.all { it.visibility == View.VISIBLE }
    }

    /** What the activity asks of the system: Robolectric draws no bar to look at. */
    private fun Activity.showsSystemBars(): Boolean {
        shadowOf(Looper.getMainLooper()).idle()
        val visible = ReflectionHelpers.callInstanceMethod<Int>(
            checkNotNull(window.insetsController),
            "getRequestedVisibleTypes"
        )
        val bars = WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
        return visible and bars == bars
    }

    private fun Activity.hasDarkBarIcons(): Boolean {
        val dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        return checkNotNull(window.insetsController).systemBarsAppearance and dark != 0
    }

    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun Activity.barsColor() = (window.decorView.background as ColorDrawable).color

    /** The bars are transparent: what shows behind them is the window background. */
    private fun barsColor() =
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup().get().barsColor()
        }

    /** For the status bar, then the navigation bar. */
    private fun darkBarIcons() = withThemeOfActivity { activity ->
        listOf(android.R.attr.windowLightStatusBar, android.R.attr.windowLightNavigationBar)
            .map { activity.themeValue(it).data != 0 }
    }

    private fun assertSplash() = withThemeOfActivity { activity ->
        assertEquals(
            activity.getColor(R.color.background),
            activity.themeValue(android.R.attr.windowSplashScreenBackground).data
        )
        // Its own drawable: from the app icon, Android draws a bigger logo in the dark theme.
        assertEquals(
            R.drawable.splash_logo,
            activity.themeValue(android.R.attr.windowSplashScreenAnimatedIcon).resourceId
        )
        // 1 is icon_preferred: a launch from another app shows the logo too.
        assertEquals(1, activity.themeValue(android.R.attr.windowSplashScreenBehavior).data)
    }

    private fun <T> withThemeOfActivity(read: (Activity) -> T) =
        Robolectric.buildActivity(MainActivity::class.java).use { read(it.setup().get()) }

    private fun Activity.themeValue(attribute: Int) =
        TypedValue().also { theme.resolveAttribute(attribute, it, true) }

    private fun insets(keyboard: Int) = WindowInsets.Builder()
        .setInsets(WindowInsets.Type.systemBars(), Insets.of(0, 100, 0, 50))
        .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, keyboard))
        .build()

    private fun View.padding() = listOf(paddingLeft, paddingTop, paddingRight, paddingBottom)
}
