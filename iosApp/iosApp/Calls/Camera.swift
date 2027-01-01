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
    private let makeCapturer: (RTCVideoCapturerDelegate) -> PhoneCapturer
    private let lock = NSLock()
    private var position = AVCaptureDevice.Position.front
    private var capturer: PhoneCapturer?
    private var isFlipping = false

    init(makeCapturer: @escaping (RTCVideoCapturerDelegate) -> PhoneCapturer = WebRtcCapturer.init) {
        self.makeCapturer = makeCapturer
    }

    var isFront: Bool { lock.withLock { position == .front } }

    func start(delegate: RTCVideoCapturerDelegate) -> Bool {
        let capturer = makeCapturer(delegate)
        guard let first = [.front, .back].first(where: capturer.has) else { return false }
        lock.withLock {
            self.capturer = capturer
            position = first
            isFlipping = false
        }
        capturer.start(first) { error in
            if let error { log.error("The camera did not start: \(error, privacy: .public)") }
        }
        return true
    }

    /// Another flip meanwhile does nothing.
    func flip(onDone: @escaping () -> Void) {
        let change = lock.withLock { () -> (PhoneCapturer, AVCaptureDevice.Position)? in
            let next: AVCaptureDevice.Position = position == .front ? .back : .front
            guard let capturer, !isFlipping, capturer.has(next) else { return nil }
            isFlipping = true
            return (capturer, next)
        }
        guard let (capturer, next) = change else { return }
        capturer.stop { [weak self] in self?.start(next, on: capturer, onDone: onDone) }
    }

    private func start(_ next: AVCaptureDevice.Position, on capturer: PhoneCapturer, onDone: @escaping () -> Void) {
        lock.withLock {
            // The call may have ended meanwhile. Asked with the lock, so that a later `stop` comes after it.
            guard self.capturer === capturer else { return }
            capturer.start(next) { [weak self] error in self?.didFlip(to: next, error: error, onDone: onDone) }
        }
    }

    private func didFlip(to next: AVCaptureDevice.Position, error: Error?, onDone: () -> Void) {
        lock.withLock {
            isFlipping = false
            if error == nil { position = next }
        }
        if let error {
            log.error("The camera did not change: \(error, privacy: .public)")
        } else {
            onDone()
        }
    }

    func stop() {
        let capturer = lock.withLock { () -> PhoneCapturer? in
            defer { self.capturer = nil }
            return self.capturer
        }
        capturer?.stop {}
    }
}

/// What sends the frames of one camera at a time. It works later, in order, and never calls back at once.
protocol PhoneCapturer: AnyObject {
    func has(_ position: AVCaptureDevice.Position) -> Bool

    /// The camera in use must be stopped first: with two at once, iOS ends the app.
    func start(_ position: AVCaptureDevice.Position, onDone: @escaping (Error?) -> Void)
    func stop(onDone: @escaping () -> Void)
}

final class WebRtcCapturer: PhoneCapturer {
    private static let width: Int32 = 1280
    private static let height: Int32 = 720
    private static let fps = 30

    private let capturer: RTCCameraVideoCapturer

    init(delegate: RTCVideoCapturerDelegate) {
        capturer = RTCCameraVideoCapturer(delegate: delegate)
    }

    func has(_ position: AVCaptureDevice.Position) -> Bool { camera(position) != nil }

    func start(_ position: AVCaptureDevice.Position, onDone: @escaping (Error?) -> Void) {
        guard let (device, format) = camera(position) else {
            DispatchQueue.main.async { onDone(AVError(.deviceNotConnected)) }
            return
        }
        capturer.startCapture(with: device, format: format, fps: Self.fps, completionHandler: onDone)
    }

    func stop(onDone: @escaping () -> Void) {
        capturer.stopCapture(completionHandler: onDone)
    }

    private func camera(_ position: AVCaptureDevice.Position) -> (AVCaptureDevice, AVCaptureDevice.Format)? {
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position),
              let format = format(of: device) else { return nil }
        return (device, format)
    }

    /// The closest to 1280×720. Many formats have the same size: the one that WebRTC prefers needs no conversion.
    private func format(of device: AVCaptureDevice) -> AVCaptureDevice.Format? {
        let preferred = capturer.preferredOutputPixelFormat()
        func distance(_ format: AVCaptureDevice.Format) -> (Int32, Int) {
            let size = CMVideoFormatDescriptionGetDimensions(format.formatDescription)
            let isPreferred = CMFormatDescriptionGetMediaSubType(format.formatDescription) == preferred
            return (abs(size.width - Self.width) + abs(size.height - Self.height), isPreferred ? 0 : 1)
        }
        return RTCCameraVideoCapturer.supportedFormats(for: device)
            .filter { $0.videoSupportedFrameRateRanges.contains { $0.maxFrameRate >= Double(Self.fps) } }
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
