import AVFoundation
import os
import Shared
import WebRTC

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "Camera")

/// Where the own video comes from. The tests, and the simulator, have no camera.
protocol CameraSource: AnyObject {
    /// Starts sending frames to `delegate`; false when there is no camera.
    func start(delegate: RTCVideoCapturerDelegate) -> Bool

    /// Changes to the camera of the other side, if there is one, and calls `onDone` once it is in use.
    func flip(onDone: @escaping () -> Void)
    func stop()
    var isFront: Bool { get }
}

/// The cameras of the phone, the front one first.
final class DeviceCamera: CameraSource {
    private static let width: Int32 = 1280
    private static let height: Int32 = 720
    private static let fps = 30

    private let lock = NSLock()
    private var position = AVCaptureDevice.Position.front
    private var capturer: RTCCameraVideoCapturer?

    var isFront: Bool { lock.withLock { position == .front } }

    func start(delegate: RTCVideoCapturerDelegate) -> Bool {
        guard let device = Self.device(.front) ?? Self.device(.back) else { return false }
        let capturer = RTCCameraVideoCapturer(delegate: delegate)
        guard let format = Self.format(of: device, for: capturer) else { return false }
        lock.withLock {
            self.capturer = capturer
            position = device.position
        }
        capturer.startCapture(with: device, format: format, fps: Self.fps) { error in
            if let error { log.error("The camera did not start: \(error, privacy: .public)") }
        }
        return true
    }

    func flip(onDone: @escaping () -> Void) {
        let current = lock.withLock { (capturer, position) }
        guard let capturer = current.0,
              let device = Self.device(current.1 == .front ? .back : .front),
              let format = Self.format(of: device, for: capturer) else { return }
        capturer.startCapture(with: device, format: format, fps: Self.fps) { [weak self] error in
            if let error {
                log.error("The camera did not change: \(error, privacy: .public)")
                return
            }
            guard let self else { return }
            lock.withLock { self.position = device.position }
            onDone()
        }
    }

    func stop() {
        let capturer = lock.withLock { () -> RTCCameraVideoCapturer? in
            defer { self.capturer = nil }
            return self.capturer
        }
        capturer?.stopCapture()
    }

    private static func device(_ position: AVCaptureDevice.Position) -> AVCaptureDevice? {
        AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position)
    }

    /// The closest to 1280×720. Many formats have the same size: the one that WebRTC prefers needs no conversion.
    private static func format(of device: AVCaptureDevice, for capturer: RTCCameraVideoCapturer) -> AVCaptureDevice.Format? {
        let preferred = capturer.preferredOutputPixelFormat()
        func distance(_ format: AVCaptureDevice.Format) -> (Int32, Int) {
            let size = CMVideoFormatDescriptionGetDimensions(format.formatDescription)
            let isPreferred = CMFormatDescriptionGetMediaSubType(format.formatDescription) == preferred
            return (abs(size.width - width) + abs(size.height - height), isPreferred ? 0 : 1)
        }
        return RTCCameraVideoCapturer.supportedFormats(for: device)
            .filter { $0.videoSupportedFrameRateRanges.contains { $0.maxFrameRate >= Double(fps) } }
            .min { distance($0) < distance($1) }
    }
}

/// The camera in use and the track that every peer is sent.
final class CameraVideo: LocalVideo {
    let track: RTCVideoTrack
    /// The camera only keeps it weakly.
    private let source: RTCVideoSource
    private let camera: CameraSource
    private let ownVideo: WebRtcVideo

    init(track: RTCVideoTrack, source: RTCVideoSource, camera: CameraSource, ownVideo: WebRtcVideo) {
        self.track = track
        self.source = source
        self.camera = camera
        self.ownVideo = ownVideo
        ownVideo.show(track, isMirrored: camera.isFront)
    }

    /// The others see black while it is off; the camera keeps running.
    func setEnabled(enabled: Bool) {
        track.isEnabled = enabled
    }

    func switchCamera() {
        camera.flip { [camera, ownVideo] in ownVideo.setMirrored(camera.isFront) }
    }

    func dispose() {
        camera.stop()
        ownVideo.detach()
    }
}
