package cat.xlagunas.conference

import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.ui.CallPermissionStatus
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVAuthorizationStatusRestricted
import kotlin.test.Test

class IosCallPermissionsTest {
    @Test
    fun givenBothAllowed_whenMapped_thenGranted() {
        assertThat(callPermissionStatus(AVAuthorizationStatusAuthorized, AVAuthorizationStatusAuthorized))
            .isEqualTo(CallPermissionStatus.Granted)
    }

    @Test
    fun givenCameraAllowedAndMicrophoneNotAsked_whenMapped_thenCanAsk() {
        assertThat(callPermissionStatus(AVAuthorizationStatusAuthorized, AVAuthorizationStatusNotDetermined))
            .isEqualTo(CallPermissionStatus.CanAsk)
    }

    @Test
    fun givenCameraAllowedAndMicrophoneDenied_whenMapped_thenDenied() {
        assertThat(callPermissionStatus(AVAuthorizationStatusAuthorized, AVAuthorizationStatusDenied))
            .isEqualTo(CallPermissionStatus.Denied)
    }

    /** Asking for the microphone would not be enough. */
    @Test
    fun givenCameraRestrictedAndMicrophoneNotAsked_whenMapped_thenDenied() {
        assertThat(callPermissionStatus(AVAuthorizationStatusRestricted, AVAuthorizationStatusNotDetermined))
            .isEqualTo(CallPermissionStatus.Denied)
    }
}
