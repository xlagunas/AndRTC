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
import org.webrtc.EglBase
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnectionFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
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

        fun createLocalVideoCapturer(cameraEnumerator: CameraEnumerator): VideoCapturer? {
            if (cameraEnumerator.deviceNames.isEmpty()) return null

            if (cameraEnumerator.deviceNames.size == 1) {
                return cameraEnumerator.createCapturer(cameraEnumerator.deviceNames[0], null)
            }
            cameraEnumerator.deviceNames.forEach {
                if (cameraEnumerator.isFrontFacing(it)) {
                    return cameraEnumerator.createCapturer(it, null)
                }
            }
            // TODO REFINE THIS pick first camera and create capturer as best effort
            return cameraEnumerator.createCapturer(cameraEnumerator.deviceNames[0], null)
        }

        /** Opens the camera and starts capturing; null when the device has no camera. Call it once per conference. */
        fun openCameraVideo(): CameraVideo? {
            val capturer = createLocalVideoCapturer(getCameraEnumerator()) ?: return null
            val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglContext)
            val videoSource = peerConnectionFactory.createVideoSource(capturer.isScreencast)
            capturer.initialize(surfaceTextureHelper, application, videoSource.capturerObserver)
            // TODO Make this dynamic
            capturer.startCapture(1280, 720, 30)

            val localVideoTrack = peerConnectionFactory.createVideoTrack(VIDEO_TRACK_ID, videoSource)
            localVideoTrack.setEnabled(true)
            localVideoTrack.addSink(proxyLocalVideoSink)
            return CameraVideo(localVideoTrack, capturer, videoSource, surfaceTextureHelper)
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
        }
    }

/** The camera capture and the local [track] that every peer connection sends. */
class CameraVideo(
    val track: VideoTrack,
    private val capturer: VideoCapturer,
    private val videoSource: VideoSource,
    private val surfaceTextureHelper: SurfaceTextureHelper,
) : LocalVideo {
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
    override fun dispose() {
        track.dispose()
        source.dispose()
    }
}
