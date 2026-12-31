package io.github.robinhil.vesprel

import android.widget.Switch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsActivityTest {
    private val engine get() = (RuntimeEnvironment.getApplication() as TestApp).engine

    @Test
    fun `the switch cannot be used before the engine has answered`() {
        withSwitch { assertFalse(it.isEnabled) }
    }

    @Test
    fun `the switch shows an enabled uBlock Origin`() {
        withSwitch {
            answer(UBLOCK)

            assertTrue(it.isEnabled)
            assertTrue(it.isChecked)
            assertEquals("Block ads", it.text.toString())
            assertEquals(emptyList<Boolean>(), engine.switches)
        }
    }

    @Test
    fun `the switch shows a disabled uBlock Origin`() {
        withSwitch {
            answer(UBLOCK.copy(enabled = false))

            assertTrue(it.isEnabled)
            assertFalse(it.isChecked)
            assertEquals(emptyList<Boolean>(), engine.switches)
        }
    }

    @Test
    fun `the switch cannot be used without uBlock Origin`() {
        withSwitch {
            answer(null)

            assertFalse(it.isEnabled)
        }
    }

    @Test
    fun `turning the switch off then on disables then enables uBlock Origin`() {
        withSwitch {
            answer(UBLOCK)

            it.performClick()
            assertFalse(it.isEnabled)
            engine.endSwitch(UBLOCK.copy(enabled = false))
            assertTrue(it.isEnabled)
            assertFalse(it.isChecked)

            it.performClick()
            engine.endSwitch(UBLOCK)

            assertTrue(it.isChecked)
            assertEquals(listOf(false, true), engine.switches)
            assertEquals(2, engine.reloads)
        }
    }

    @Test
    fun `a change the engine refuses leaves the switch as it was`() {
        withSwitch {
            answer(UBLOCK)

            it.performClick()
            engine.endSwitch(null)
            engine.answerSearch(UBLOCK)

            assertTrue(it.isEnabled)
            assertTrue(it.isChecked)
            assertEquals(listOf(false), engine.switches)
        }
    }

    @Test
    @Config(qualifiers = "fr")
    fun `the switch is in French on a French phone`() {
        withSwitch { assertEquals("Bloquer les pubs", it.text.toString()) }
    }

    /** Answers the search of the launch, then the one of the settings. */
    private fun answer(ublock: Extension?) {
        engine.answerSearch(ublock)
        engine.answerSearch(ublock)
    }

    private fun withSwitch(test: (Switch) -> Unit) =
        Robolectric.buildActivity(SettingsActivity::class.java).use {
            test(it.setup().get().findViewById(R.id.block_ads))
        }
}
