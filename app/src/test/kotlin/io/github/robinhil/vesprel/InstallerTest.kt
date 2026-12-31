package io.github.robinhil.vesprel

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.solrudev.ackpine.installer.InstallFailure
import ru.solrudev.ackpine.session.parameters.Confirmation

/** What is asked of Ackpine and what its answers mean. The installation itself needs a phone. */
@RunWith(RobolectricTestRunner::class)
class InstallerTest {
    @Test
    fun `Android is asked to confirm at once, and always asks the user`() {
        val parameters = installParameters(File("/cache/update/vesprel.apk"))

        assertEquals(Confirmation.IMMEDIATE, parameters.confirmation)
        assertEquals(true, parameters.requireUserAction)
        assertEquals(
            listOf("file:///cache/update/vesprel.apk"),
            parameters.apks.toList().map { it.toString() }
        )
    }

    @Test
    fun `only an abort is a refusal of the user`() {
        assertEquals(InstallResult.DECLINED, resultOf(InstallFailure.Aborted("declined")))
        listOf(
            InstallFailure.Blocked("blocked"),
            InstallFailure.Conflict("conflict"),
            InstallFailure.Exceptional(IllegalStateException()),
            InstallFailure.Generic("generic"),
            InstallFailure.Incompatible("incompatible"),
            InstallFailure.Invalid("invalid"),
            InstallFailure.Storage("full"),
            InstallFailure.Timeout("late")
        ).forEach { assertEquals(it.toString(), InstallResult.FAILED, resultOf(it)) }
    }
}
