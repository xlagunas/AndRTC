import WebRTC
import XCTest
@testable import Viv

final class MicrophoneAudioTests: XCTestCase {
    private let factory = RTCPeerConnectionFactory()

    /// Changing the audio session can take long, and the call opens and closes on the main thread.
    func test_givenASlowSession_whenOpenedAndClosed_thenTheMainThreadDoesNotWaitAndTheOrderIsKept() {
        let session = FakeAudioSession()
        session.delay = 0.3
        let start = Date()

        let microphone = MicrophoneAudio(track: factory.audioTrack(withTrackId: "a"), session: session)
        microphone.dispose()

        XCTAssertLessThan(Date().timeIntervalSince(start), 0.2)
        awaitUntil("the session is closed") { session.changes == ["activate", "deactivate"] }
        XCTAssertFalse(session.usedMainThread)
    }

    /// The next call counts on it: WebRTC counts the activations, and one too few leaves it without sound.
    func test_givenTheSessionCouldNotBeActivated_whenClosed_thenItIsNotDeactivated() {
        let failing = FakeAudioSession()
        failing.fails = true
        let next = FakeAudioSession()

        MicrophoneAudio(track: factory.audioTrack(withTrackId: "a"), session: failing).dispose()
        MicrophoneAudio(track: factory.audioTrack(withTrackId: "b"), session: next).dispose()

        awaitUntil("the next call is over") { next.changes == ["activate", "deactivate"] }
        XCTAssertEqual(failing.changes, ["activate"])
    }
}

private final class FakeAudioSession: CallAudioSession {
    var delay: TimeInterval = 0
    var fails = false
    private let lock = NSLock()
    private var recorded: [String] = []
    private var onMain = false

    var changes: [String] { lock.withLock { recorded } }
    var usedMainThread: Bool { lock.withLock { onMain } }

    func activate() throws {
        Thread.sleep(forTimeInterval: delay)
        record("activate")
        if fails { throw NSError(domain: "test", code: 1) }
    }

    func deactivate() throws { record("deactivate") }

    private func record(_ change: String) {
        lock.withLock {
            recorded.append(change)
            onMain = onMain || Thread.isMainThread
        }
    }
}
