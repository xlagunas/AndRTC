import AVFoundation
import WebRTC
import XCTest

@testable import Viv

final class DeviceCameraTests: XCTestCase {
    private let capturer = FakeCapturer()
    private lazy var camera = DeviceCamera { [capturer] _ in capturer }

    func test_givenTheFrontCamera_whenFlipped_thenItStopsBeforeTheBackOneStarts() {
        XCTAssertTrue(camera.start(delegate: FrameLog()))

        let done = expectation(description: "flipped")
        camera.flip { done.fulfill() }
        wait(for: [done], timeout: 5)

        XCTAssertEqual(capturer.events, ["start front", "stop", "start back"])
        XCTAssertFalse(camera.isFront)
    }

    func test_givenAFlipGoingOn_whenFlippedAgain_thenItOnlyChangesOnce() {
        XCTAssertTrue(camera.start(delegate: FrameLog()))

        let done = expectation(description: "flipped")
        capturer.whilePaused {
            camera.flip { done.fulfill() }
            camera.flip { XCTFail("The second tap changed the camera") }
        }
        wait(for: [done], timeout: 5)

        XCTAssertEqual(capturer.events, ["start front", "stop", "start back"])
    }

    func test_givenAFlipDone_whenFlippedAgain_thenTheFrontCameraIsBack() {
        XCTAssertTrue(camera.start(delegate: FrameLog()))

        for _ in 0 ..< 2 {
            let done = expectation(description: "flipped")
            camera.flip { done.fulfill() }
            wait(for: [done], timeout: 5)
        }

        XCTAssertEqual(capturer.events, ["start front", "stop", "start back", "stop", "start front"])
        XCTAssertTrue(camera.isFront)
    }

    func test_givenAFlipGoingOn_whenTheCallEnds_thenNoCameraIsLeftOn() {
        XCTAssertTrue(camera.start(delegate: FrameLog()))

        capturer.whilePaused {
            camera.flip {}
            camera.stop()
        }

        XCTAssertEqual(capturer.events.last, "stop")
        XCTAssertFalse(capturer.events.contains("start back"))
    }

    /// The real cameras: only on a phone, with the permission already given.
    func test_givenThePhone_whenFlippedTwice_thenEveryCameraSendsFrames() throws {
        try XCTSkipIf(AVCaptureDevice.default(for: .video) == nil, "The simulator has no camera")
        try XCTSkipIf(AVCaptureDevice.authorizationStatus(for: .video) != .authorized, "No permission for the camera")
        let camera = DeviceCamera()
        let frames = FrameLog()
        XCTAssertTrue(camera.start(delegate: frames))
        defer { camera.stop() }
        awaitUntil("the front camera sends frames") { frames.count > 5 }

        for isFront in [false, true] {
            let done = expectation(description: "flipped")
            camera.flip { done.fulfill() }
            wait(for: [done], timeout: 10)
            XCTAssertEqual(camera.isFront, isFront)
            let before = frames.count
            awaitUntil("the other camera sends frames") { frames.count > before + 10 }
        }
    }
}

/// Runs what it is asked in order and later, like the real one.
private final class FakeCapturer: PhoneCapturer {
    private let queue = DispatchQueue(label: "FakeCapturer")
    private var log: [String] = []

    /// Everything asked so far, and what that asked in turn.
    var events: [String] {
        for _ in 0 ..< 3 { queue.sync {} }
        return queue.sync { log }
    }

    func has(_: AVCaptureDevice.Position) -> Bool { true }

    func start(_ position: AVCaptureDevice.Position, onDone: @escaping (Error?) -> Void) {
        queue.async {
            self.log.append(position == .front ? "start front" : "start back")
            onDone(nil)
        }
    }

    func stop(onDone: @escaping () -> Void) {
        queue.async {
            self.log.append("stop")
            onDone()
        }
    }

    /// Nothing asked in `block` happens until it ends.
    func whilePaused(_ block: () -> Void) {
        queue.suspend()
        block()
        queue.resume()
    }
}

private final class FrameLog: NSObject, RTCVideoCapturerDelegate {
    private let lock = NSLock()
    private var received = 0

    var count: Int { lock.withLock { received } }

    func capturer(_: RTCVideoCapturer, didCapture _: RTCVideoFrame) {
        lock.withLock { received += 1 }
    }
}
