package cat.xlagunas.conference.ui

import android.Manifest
import cat.xlagunas.conference.domain.MediaRequest

/**
 * Runtime permissions needed for the media in [request]: CAMERA for video, then RECORD_AUDIO
 * for audio.
 */
internal fun requiredPermissions(request: MediaRequest): Array<String> =
    listOfNotNull(
        Manifest.permission.CAMERA.takeIf { request.video },
        Manifest.permission.RECORD_AUDIO.takeIf { request.audio },
    ).toTypedArray()
