package io.github.robinhil.vesprel

import io.github.robinhil.vesprel.Blocker.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class BlockerTest {
    private val engine = FakeEngine()
    private val states = mutableListOf<State>()
    private val blocker = Blocker(engine).apply { observe(states::add) }

    private val video = "https://youtu.be/dQw4w9WgXcQ"

    private val mozilla =
        "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

    @Test
    fun `nothing is requested before the engine has answered`() {
        assertEquals(listOf(State.CHECKING), states)
        assertEquals(0, engine.homeRequests)
        assertEquals(emptyList<String>(), engine.installations)
    }

    @Test
    fun `a missing uBlock Origin is installed from Mozilla before YouTube`() {
        engine.answerSearch(null)

        assertEquals(listOf(State.CHECKING, State.INSTALLING), states)
        assertEquals(listOf(mozilla), engine.installations)
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `YouTube opens once the installation has succeeded`() {
        engine.answerSearch(null)

        engine.endInstallation(UBLOCK)

        assertEquals(State.INSTALLED, states.last())
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `an installed uBlock Origin opens YouTube without any installation`() {
        engine.answerSearch(UBLOCK)

        assertEquals(listOf(State.CHECKING, State.INSTALLED), states)
        assertEquals(emptyList<String>(), engine.installations)
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `a failed installation keeps YouTube closed`() {
        engine.answerSearch(null)

        engine.endInstallation(null)

        assertEquals(State.FAILED, states.last())
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `a retry starts the installation again`() {
        engine.answerSearch(null)
        engine.endInstallation(null)

        blocker.retry()
        assertEquals(State.INSTALLING, states.last())
        engine.answerSearch(null)

        assertEquals(listOf(mozilla, mozilla), engine.installations)
        assertEquals(0, engine.homeRequests)
        engine.endInstallation(UBLOCK)
        assertEquals(State.INSTALLED, states.last())
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `a page asked during the installation opens in place of the home page once it succeeded`() {
        engine.answerSearch(null)

        blocker.open(video)
        assertEquals(emptyList<String>(), engine.opened)
        engine.endInstallation(UBLOCK)

        assertEquals(listOf(video), engine.opened)
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `a page asked before the engine has answered waits for it`() {
        blocker.open(video)
        assertEquals(emptyList<String>(), engine.opened)

        engine.answerSearch(UBLOCK)

        assertEquals(listOf(video), engine.opened)
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `a page asked while the installation is failed opens after the retry`() {
        engine.answerSearch(null)
        engine.endInstallation(null)

        blocker.open(video)
        assertEquals(emptyList<String>(), engine.opened)
        blocker.retry()
        engine.answerSearch(null)
        engine.endInstallation(UBLOCK)

        assertEquals(listOf(video), engine.opened)
    }

    @Test
    fun `of the pages asked while waiting, only the last one opens`() {
        blocker.open("https://youtu.be/first")
        blocker.open(video)

        engine.answerSearch(UBLOCK)

        assertEquals(listOf(video), engine.opened)
    }

    @Test
    fun `once uBlock Origin is installed, a page opens at once`() {
        engine.answerSearch(UBLOCK)

        blocker.open(video)

        assertEquals(listOf(video), engine.opened)
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `a second retry does not start a second installation`() {
        engine.answerSearch(null)
        engine.endInstallation(null)

        blocker.retry()
        blocker.retry()
        engine.answerSearch(null)
        blocker.retry()

        assertEquals(2, engine.installations.size)
    }

    @Test
    fun `an engine that cannot tell keeps YouTube closed until a retry`() {
        engine.failSearch()

        assertEquals(State.FAILED, states.last())
        assertEquals(0, engine.homeRequests)
        assertEquals(emptyList<String>(), engine.installations)

        blocker.retry()
        engine.answerSearch(UBLOCK)

        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `only uBlock Origin passes the install prompt`() {
        engine.answerSearch(null)

        assertTrue(engine.acceptsPrompt("uBlock0@raymondhill.net"))
        assertFalse(engine.acceptsPrompt("other@example.org"))
        assertFalse(engine.acceptsPrompt("ublock0@raymondhill.net"))
    }

    @Test
    fun `an installed uBlock Origin is updated once, without the page waiting`() {
        engine.answerSearch(UBLOCK)

        assertEquals(1, engine.homeRequests)
        assertEquals(State.INSTALLED, states.last())
        assertEquals(1, engine.updates)
    }

    @Test
    fun `a fresh installation is not updated`() {
        engine.answerSearch(null)
        engine.endInstallation(UBLOCK)

        assertEquals(0, engine.updates)
    }

    @Test
    fun `a failed update changes nothing`() {
        engine.answerSearch(UBLOCK)

        engine.endUpdate(null)

        assertEquals(listOf(State.CHECKING, State.INSTALLED), states)
        assertEquals(1, engine.homeRequests)
        assertEquals(0, engine.reloads)
    }

    @Test
    fun `only uBlock Origin may get new permissions with an update`() {
        engine.answerSearch(UBLOCK)

        assertTrue(engine.acceptsPrompt("uBlock0@raymondhill.net"))
        assertFalse(engine.acceptsPrompt("other@example.org"))
    }

    @Test
    fun `the version and the state are logged once uBlock Origin is ready`() {
        engine.answerSearch(UBLOCK.copy(enabled = false))
        engine.endUpdate(Extension("1.78.2", enabled = false))

        assertEquals(
            listOf("uBlock Origin 1.77.4, enabled: false", "uBlock Origin 1.78.2, enabled: false"),
            logged()
        )
    }

    @Test
    fun `an installation is logged too`() {
        engine.answerSearch(null)
        engine.endInstallation(UBLOCK)

        assertEquals(listOf("uBlock Origin 1.77.4, enabled: true"), logged())
    }

    @Test
    fun `another package takes the place of the latest one`() {
        val other = FakeEngine()
        Blocker(other, "https://example.org/older.xpi")

        other.answerSearch(null)

        assertEquals(listOf("https://example.org/older.xpi"), other.installations)
    }

    @Test
    fun `a change of the switch reloads the page once the engine has made it`() {
        engine.answerSearch(UBLOCK)
        val answers = mutableListOf<Extension?>()

        blocker.setEnabled(false, answers::add)

        assertEquals(listOf(false), engine.switches)
        assertEquals(0, engine.reloads)
        engine.endSwitch(UBLOCK.copy(enabled = false))
        assertEquals(1, engine.reloads)
        assertEquals(listOf<Extension?>(UBLOCK.copy(enabled = false)), answers)
    }

    @Test
    fun `a failed change answers the state of the engine without reloading`() {
        engine.answerSearch(UBLOCK)
        val answers = mutableListOf<Extension?>()

        blocker.setEnabled(false, answers::add)
        engine.endSwitch(null)
        engine.answerSearch(UBLOCK)

        assertEquals(0, engine.reloads)
        assertEquals(listOf<Extension?>(UBLOCK), answers)
    }

    private fun logged() = ShadowLog.getLogsForTag("Vesprel").map { it.msg }
}
