import QuartzCore
import WebRTC

@testable import Viv

/// A camera that makes its own frames, 30 a second: light and always changing.
final class FrameSource: CameraSource {
    private let queue = DispatchQueue(label: "FrameSource")
    private var timer: DispatchSourceTimer?
    private var count = 0
    private var size = (width: 320, height: 240)
    private(set) var isFront = true

    func start(delegate: RTCVideoCapturerDelegate) -> Bool {
        let capturer = RTCVideoCapturer(delegate: delegate)
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now(), repeating: 1.0 / 30)
        timer.setEventHandler { [weak self] in
            guard let frame = self?.nextFrame() else { return }
            delegate.capturer(capturer, didCapture: frame)
        }
        timer.resume()
        self.timer = timer
        return true
    }

    func flip(onDone: @escaping () -> Void) {
        isFront.toggle()
        onDone()
    }

    func stop() {
        timer?.cancel()
        timer = nil
    }

    func resize(width: Int, height: Int) {
        queue.sync { size = (width, height) }
    }

    private func nextFrame() -> RTCVideoFrame? {
        var created: CVPixelBuffer?
        let attributes = [kCVPixelBufferIOSurfacePropertiesKey: [:]] as CFDictionary
        CVPixelBufferCreate(nil, size.width, size.height, kCVPixelFormatType_32BGRA, attributes, &created)
        guard let buffer = created else { return nil }
        count += 1
        CVPixelBufferLockBaseAddress(buffer, [])
        let bytes = CVPixelBufferGetBytesPerRow(buffer) * size.height
        memset(CVPixelBufferGetBaseAddress(buffer), Int32(150 + count % 100), bytes)
        CVPixelBufferUnlockBaseAddress(buffer, [])
        return RTCVideoFrame(
            buffer: RTCCVPixelBuffer(pixelBuffer: buffer),
            rotation: ._0,
            timeStampNs: Int64(CACurrentMediaTime() * 1e9)
        )
    }
}

/// A phone without a camera.
final class NoCamera: CameraSource {
    let isFront = false
    func start(delegate _: RTCVideoCapturerDelegate) -> Bool { false }
    func flip(onDone _: @escaping () -> Void) {}
    func stop() {}
}

/// Counts the frames it gets and how light the last one was, from 0 to 255.
final class FrameCounter: NSObject, RTCVideoRenderer {
    private let lock = NSLock()
    private var received = 0
    private var luma: Double?

    var count: Int { lock.withLock { received } }
    var lastLuma: Double? { lock.withLock { luma } }

    func setSize(_: CGSize) {}

    func renderFrame(_ frame: RTCVideoFrame?) {
        guard let image = frame?.buffer.toI420() else { return }
        var sum = 0
        for x in 0 ..< Int(image.width) { sum += Int(image.dataY[x]) }
        lock.withLock {
            received += 1
            luma = Double(sum) / Double(image.width)
        }
    }
}
