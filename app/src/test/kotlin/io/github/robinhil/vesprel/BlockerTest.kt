package io.github.robinhil.vesprel

import io.github.robinhil.vesprel.Blocker.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockerTest {
    private val engine = FakeEngine()
    private val states = mutableListOf<State>()
    private val blocker = Blocker(engine).apply { observe(states::add) }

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
        engine.answerSearch(found = false)

        assertEquals(listOf(State.CHECKING, State.INSTALLING), states)
        assertEquals(listOf(mozilla), engine.installations)
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `YouTube opens once the installation has succeeded`() {
        engine.answerSearch(found = false)

        engine.endInstallation(success = true)

        assertEquals(State.INSTALLED, states.last())
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `an installed uBlock Origin opens YouTube without any installation`() {
        engine.answerSearch(found = true)

        assertEquals(listOf(State.CHECKING, State.INSTALLED), states)
        assertEquals(emptyList<String>(), engine.installations)
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `a failed installation keeps YouTube closed`() {
        engine.answerSearch(found = false)

        engine.endInstallation(success = false)

        assertEquals(State.FAILED, states.last())
        assertEquals(0, engine.homeRequests)
    }

    @Test
    fun `a retry starts the installation again`() {
        engine.answerSearch(found = false)
        engine.endInstallation(success = false)

        blocker.retry()
        assertEquals(State.INSTALLING, states.last())
        engine.answerSearch(found = false)

        assertEquals(listOf(mozilla, mozilla), engine.installations)
        assertEquals(0, engine.homeRequests)
        engine.endInstallation(success = true)
        assertEquals(State.INSTALLED, states.last())
        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `a second retry does not start a second installation`() {
        engine.answerSearch(found = false)
        engine.endInstallation(success = false)

        blocker.retry()
        blocker.retry()
        engine.answerSearch(found = false)
        blocker.retry()

        assertEquals(2, engine.installations.size)
    }

    @Test
    fun `an engine that cannot tell keeps YouTube closed until a retry`() {
        engine.answerSearch(found = null)

        assertEquals(State.FAILED, states.last())
        assertEquals(0, engine.homeRequests)
        assertEquals(emptyList<String>(), engine.installations)

        blocker.retry()
        engine.answerSearch(found = true)

        assertEquals(1, engine.homeRequests)
    }

    @Test
    fun `only uBlock Origin passes the install prompt`() {
        engine.answerSearch(found = false)

        assertTrue(engine.acceptsPrompt("uBlock0@raymondhill.net"))
        assertFalse(engine.acceptsPrompt("other@example.org"))
        assertFalse(engine.acceptsPrompt("ublock0@raymondhill.net"))
    }
}
