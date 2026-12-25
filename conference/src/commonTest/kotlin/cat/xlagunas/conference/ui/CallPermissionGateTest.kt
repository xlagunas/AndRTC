package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class CallPermissionGateTest {
    private class FakeCallPermissions(var current: CallPermissionStatus) : CallPermissions {
        /** What the user answers to the next request. */
        var answer = CallPermissionStatus.Granted
        var requests = 0
        var settingsOpened = 0

        override fun status() = current

        override suspend fun request() {
            requests++
            current = answer
        }

        override fun openSettings() {
            settingsOpened++
        }
    }

    private var starts = 0

    private fun gate(permissions: CallPermissions) = CallPermissionGate(permissions) { starts++ }

    @Test
    fun givenGranted_whenChecked_thenStartsWithoutAScreen() {
        val gate = gate(FakeCallPermissions(CallPermissionStatus.Granted))

        gate.check()

        assertThat(starts).isEqualTo(1)
        assertThat(gate.screen.value).isNull()
    }

    @Test
    fun givenCanAsk_whenChecked_thenExplains() {
        val permissions = FakeCallPermissions(CallPermissionStatus.CanAsk)
        val gate = gate(permissions)

        gate.check()

        assertThat(gate.screen.value).isEqualTo(PermissionsScreenMode.Explain)
        assertThat(permissions.requests).isEqualTo(0)
        assertThat(starts).isEqualTo(0)
    }

    @Test
    fun givenExplaining_whenAllowedAndGranted_thenHidesTheScreenAndStartsOnce() =
        runTest {
            val gate = gate(FakeCallPermissions(CallPermissionStatus.CanAsk))
            gate.check()

            gate.allow()
            // Closing the question of the system brings the app back to the front.
            gate.check()

            assertThat(gate.screen.value).isNull()
            assertThat(starts).isEqualTo(1)
        }

    @Test
    fun givenExplaining_whenAllowedAndDenied_thenPointsToSettings() =
        runTest {
            val permissions = FakeCallPermissions(CallPermissionStatus.CanAsk).apply { answer = CallPermissionStatus.Denied }
            val gate = gate(permissions)
            gate.check()

            gate.allow()

            assertThat(gate.screen.value).isEqualTo(PermissionsScreenMode.Settings)
            assertThat(permissions.settingsOpened).isEqualTo(0)
            assertThat(starts).isEqualTo(0)
        }

    @Test
    fun givenDenied_whenAllowed_thenOpensSettings() =
        runTest {
            val permissions = FakeCallPermissions(CallPermissionStatus.Denied)
            val gate = gate(permissions)
            gate.check()
            assertThat(gate.screen.value).isEqualTo(PermissionsScreenMode.Settings)

            gate.allow()

            assertThat(permissions.settingsOpened).isEqualTo(1)
            assertThat(permissions.requests).isEqualTo(0)
        }

    @Test
    fun givenPointingToSettings_whenBackWithTheGrant_thenStarts() {
        val permissions = FakeCallPermissions(CallPermissionStatus.Denied)
        val gate = gate(permissions)
        gate.check()

        permissions.current = CallPermissionStatus.Granted
        gate.check()

        assertThat(gate.screen.value).isNull()
        assertThat(starts).isEqualTo(1)
    }

    @Test
    fun givenStarted_whenCheckedAgain_thenDoesNotStartTwice() {
        val gate = gate(FakeCallPermissions(CallPermissionStatus.Granted))
        gate.check()

        gate.check()

        assertThat(starts).isEqualTo(1)
    }
}
