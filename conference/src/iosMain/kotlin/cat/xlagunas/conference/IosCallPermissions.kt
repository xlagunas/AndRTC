package cat.xlagunas.conference

import cat.xlagunas.conference.ui.CallPermissionStatus
import cat.xlagunas.conference.ui.CallPermissions
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAuthorizationStatus
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaType
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import kotlin.coroutines.resume

/** iOS asks only once for each: when one was denied, asking for the other is not enough. */
internal fun callPermissionStatus(
    camera: AVAuthorizationStatus,
    microphone: AVAuthorizationStatus,
): CallPermissionStatus {
    val both = listOf(camera, microphone)
    return when {
        both.all { it == AVAuthorizationStatusAuthorized } -> CallPermissionStatus.Granted
        both.all { it == AVAuthorizationStatusAuthorized || it == AVAuthorizationStatusNotDetermined } -> CallPermissionStatus.CanAsk
        else -> CallPermissionStatus.Denied
    }
}

class IosCallPermissions : CallPermissions {
    override fun status(): CallPermissionStatus =
        callPermissionStatus(
            camera = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo),
            microphone = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeAudio),
        )

    override suspend fun request() {
        // Without the camera there is no call: no need to ask for more.
        if (ask(AVMediaTypeVideo)) ask(AVMediaTypeAudio)
    }

    /** Answers at once when it was already asked. */
    private suspend fun ask(type: AVMediaType): Boolean =
        suspendCancellableCoroutine { continuation ->
            AVCaptureDevice.requestAccessForMediaType(type) { granted -> continuation.resume(granted) }
        }

    override fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }
}
