package cat.xlagunas.viv.notification

import assertk.assertThat
import assertk.assertions.isEqualTo
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import kotlin.test.Test

class IosNotificationAccessTest {
    @Test
    fun givenNeverAsked_whenMapped_thenOffAndPermissionNeeded() {
        assertThat(accessFor(UNAuthorizationStatusNotDetermined)).isEqualTo(Access(enabled = false, needsPermission = true))
    }

    @Test
    fun givenDenied_whenMapped_thenOffAndNothingToAsk() {
        assertThat(accessFor(UNAuthorizationStatusDenied)).isEqualTo(Access(enabled = false, needsPermission = false))
    }

    @Test
    fun givenAnyKindOfPermission_whenMapped_thenOn() {
        val granted = Access(enabled = true, needsPermission = false)

        assertThat(accessFor(UNAuthorizationStatusAuthorized)).isEqualTo(granted)
        assertThat(accessFor(UNAuthorizationStatusProvisional)).isEqualTo(granted)
        assertThat(accessFor(UNAuthorizationStatusEphemeral)).isEqualTo(granted)
    }

    @Test
    fun givenSystemNotAskedYet_whenRead_thenNoWarningAndNoQuestion() {
        val access = IosNotificationAccess()

        assertThat(access.areEnabled()).isEqualTo(true)
        assertThat(access.needsPermission()).isEqualTo(false)
    }
}
