package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class PermissionsScreenModeTest {
    @Test
    fun givenStart_whenNextMode_thenHidden() {
        assertThat(PermissionsOutcome.Start.nextScreenMode(PermissionsScreenMode.Explain)).isNull()
    }

    @Test
    fun givenShowRetry_whenNextMode_thenExplain() {
        assertThat(PermissionsOutcome.ShowRetry.nextScreenMode(PermissionsScreenMode.Settings))
            .isEqualTo(PermissionsScreenMode.Explain)
        assertThat(PermissionsOutcome.ShowRetry.nextScreenMode(null))
            .isEqualTo(PermissionsScreenMode.Explain)
    }

    @Test
    fun givenShowSettings_whenNextMode_thenSettings() {
        assertThat(PermissionsOutcome.ShowSettings.nextScreenMode(PermissionsScreenMode.Explain))
            .isEqualTo(PermissionsScreenMode.Settings)
    }

    @Test
    fun givenIgnore_whenNextMode_thenKeepsCurrent() {
        assertThat(PermissionsOutcome.Ignore.nextScreenMode(PermissionsScreenMode.Explain))
            .isEqualTo(PermissionsScreenMode.Explain)
        assertThat(PermissionsOutcome.Ignore.nextScreenMode(PermissionsScreenMode.Settings))
            .isEqualTo(PermissionsScreenMode.Settings)
        assertThat(PermissionsOutcome.Ignore.nextScreenMode(null)).isNull()
    }

    @Test
    fun givenSavedValue_whenFromSaved_thenRoundTrips() {
        PermissionsScreenMode.entries.forEach { mode ->
            assertThat(permissionsScreenModeFromSaved(mode.savedValue)).isEqualTo(mode)
        }
    }

    @Test
    fun givenUnknownOrNull_whenFromSaved_thenNull() {
        assertThat(permissionsScreenModeFromSaved("retry")).isNull()
        assertThat(permissionsScreenModeFromSaved(null)).isNull()
    }

    @Test
    fun givenAllPermissionsGranted_whenCallStarts_thenNoPermissionsScreen() {
        assertThat(initialPermissionsScreenMode(allGranted = true)).isNull()
    }

    @Test
    fun givenAPermissionMissing_whenCallStarts_thenExplanationScreenShown() {
        assertThat(initialPermissionsScreenMode(allGranted = false)).isEqualTo(PermissionsScreenMode.Explain)
    }
}
