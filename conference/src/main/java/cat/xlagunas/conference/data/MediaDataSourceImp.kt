package cat.xlagunas.conference.data

import android.app.Application
import cat.xlagunas.conference.domain.LocalAudio
import cat.xlagunas.conference.domain.LocalVideo
import co.touchlab.kermit.Logger
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.EglBase
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnectionFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import javax.inject.Inject

private val log = Logger.withTag("MediaDataSourceImp")

class MediaDataSourceImp
    @Inject
    constructor(
        private val application: Application,
        private val peerConnectionFactory: PeerConnectionFactory,
        private val eglContext: EglBase.Context,
    ) {
        val proxyLocalVideoSink = ProxyVideoSink()

        fun getCameraEnumerator(): CameraEnumerator {
            return if (Camera2Enumerator.isSupported(application)) {
                Camera2Enumerator(application)
            } else {
                Camera1Enumerator(false)
            }
        }

        /** Picks the front camera, else the first one; null when the device has no camera. */
        fun selectCameraDevice(cameraEnumerator: CameraEnumerator): String? {
            val deviceNames = cameraEnumerator.deviceNames
            return deviceNames.firstOrNull { cameraEnumerator.isFrontFacing(it) } ?: deviceNames.firstOrNull()
        }

        /**
         * Opens the camera and starts capturing at the supported format closest to
         * [CAPTURE_WIDTH]×[CAPTURE_HEIGHT] @ [CAPTURE_FPS]; null when the device has no camera.
         * Call it once per conference.
         */
        fun openCameraVideo(): CameraVideo? {
            val enumerator = getCameraEnumerator()
            val deviceName = selectCameraDevice(enumerator) ?: return null
            val capturer = enumerator.createCapturer(deviceName, null)
            val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglContext)
            val videoSource = peerConnectionFactory.createVideoSource(capturer.isScreencast)
            capturer.initialize(surfaceTextureHelper, application, videoSource.capturerObserver)
            val format = enumerator.captureFormatFor(deviceName)
            capturer.startCapture(format.width, format.height, format.fps)

            val localVideoTrack = peerConnectionFactory.createVideoTrack(VIDEO_TRACK_ID, videoSource)
            localVideoTrack.setEnabled(true)
            localVideoTrack.addSink(proxyLocalVideoSink)
            return CameraVideo(localVideoTrack, capturer, videoSource, surfaceTextureHelper, enumerator, deviceName)
        }

        /** Opens the microphone; call it once per conference. */
        fun openMicrophoneAudio(): MicrophoneAudio {
            val source = peerConnectionFactory.createAudioSource(MediaConstraints())
            val track = peerConnectionFactory.createAudioTrack(AUDIO_TRACK_ID, source)
            return MicrophoneAudio(track, source)
        }

        companion object {
            const val VIDEO_TRACK_ID: String = "VIDEO_TRACK_ID"
            const val AUDIO_TRACK_ID: String = "AUDIO_TRACK_ID"

            /** The id of the single stream every local track belongs to. */
            const val STREAM_ID: String = "VIV_STREAM"

            const val CAPTURE_WIDTH: Int = 1280
            const val CAPTURE_HEIGHT: Int = 720
            const val CAPTURE_FPS: Int = 30
        }
    }

/** The supported format of [deviceName] closest to the fixed capture target, or the target itself. */
private fun CameraEnumerator.captureFormatFor(deviceName: String): CaptureSize {
    val target = CaptureSize(MediaDataSourceImp.CAPTURE_WIDTH, MediaDataSourceImp.CAPTURE_HEIGHT, MediaDataSourceImp.CAPTURE_FPS)
    val supported = getSupportedFormats(deviceName).orEmpty().map { it.toCaptureSize() }
    return closestCaptureFormat(supported, target) ?: target
}

/** The camera capture and the local [track] that every peer connection sends. */
class CameraVideo(
    val track: VideoTrack,
    private val capturer: CameraVideoCapturer,
    private val videoSource: VideoSource,
    private val surfaceTextureHelper: SurfaceTextureHelper,
    private val enumerator: CameraEnumerator,
    @Volatile private var deviceName: String,
) : LocalVideo {
    /** Turns the sent track on or off; the capture keeps running. */
    fun setEnabled(enabled: Boolean) {
        track.setEnabled(enabled)
    }

    /** Switches to the next camera facing the other way; a no-op with a single camera. */
    @Synchronized
    fun switchCamera() {
        val deviceNames = enumerator.deviceNames
        if (deviceNames.size < 2) return
        val current = deviceNames.indexOf(deviceName)
        val currentIsFront = enumerator.isFrontFacing(deviceName)
        val otherDevice =
            (1 until deviceNames.size)
                .map { deviceNames[(current + it).mod(deviceNames.size)] }
                .firstOrNull { enumerator.isFrontFacing(it) != currentIsFront }
                ?: return
        // The switch is asynchronous: the device and its format are updated on the camera thread once
        // the new session opened, so nothing blocks here and a failed switch keeps the current device.
        capturer.switchCamera(
            object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    deviceName = otherDevice
                    val format = enumerator.captureFormatFor(otherDevice)
                    capturer.changeCaptureFormat(format.width, format.height, format.fps)
                }

                override fun onCameraSwitchError(errorDescription: String?) {
                    log.w { "Camera switch to $otherDevice failed: $errorDescription" }
                }
            },
            otherDevice,
        )
    }

    override fun dispose() {
        try {
            capturer.stopCapture()
        } catch (e: InterruptedException) {
            log.w("Interrupted while stopping the camera capture", e)
            Thread.currentThread().interrupt()
        }
        capturer.dispose()
        track.dispose()
        videoSource.dispose()
        surfaceTextureHelper.dispose()
    }
}

/** The microphone capture and the local [track] that every peer connection sends. */
class MicrophoneAudio(
    val track: AudioTrack,
    private val source: AudioSource,
) : LocalAudio {
    /** Mutes or unmutes the sent track. */
    fun setEnabled(enabled: Boolean) {
        track.setEnabled(enabled)
    }

    override fun dispose() {
        track.dispose()
        source.dispose()
    }
}
