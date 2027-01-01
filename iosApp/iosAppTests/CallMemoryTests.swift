import Shared
import XCTest

@testable import Viv

/// A finished call leaves nothing in memory. Kotlin cannot free a cycle that goes through Swift by itself.
final class CallMemoryTests: XCTestCase {
    private static let nobody = URL(string: "http://127.0.0.1:9")!

    private final class Something {}

    /// Makes what a call makes, without keeping it.
    private final class ForgetfulNativeCalls: NativeCalls {
        weak var engine: FakeEngine?
        weak var connection: SocketIOConnection?

        func peerEngine() -> PeerEngine {
            let engine = FakeEngine()
            self.engine = engine
            return engine
        }

        func signalingConnection(url _: String) -> SignalingConnection {
            let connection = SocketIOConnection(url: CallMemoryTests.nobody)
            self.connection = connection
            return connection
        }
    }

    func test_givenListeners_whenDisconnected_thenTheyAreForgotten() {
        let connection = SocketIOConnection(url: Self.nobody)
        weak var captured: Something?
        autoreleasepool {
            let something = Something()
            captured = something
            connection.onConnected { _ = something }
            _ = connection.on(event: "NEW_USER") { _ in _ = something }
        }
        XCTAssertNotNil(captured)

        connection.disconnect()

        XCTAssertNil(captured)
    }

    /// All in one test, because the garbage collector of Kotlin runs about every 10 s and needs a few turns.
    func test_givenCalls_whenClosed_thenTheirEnginesAndConnectionsAreFreed() throws {
        let calls: [(name: String, native: ForgetfulNativeCalls)] = [
            ("first", ForgetfulNativeCalls()), ("second", ForgetfulNativeCalls()),
            ("never started", ForgetfulNativeCalls()), ("from the launcher", ForgetfulNativeCalls()),
        ]
        try show(calls[0].native, .granted)
        try show(calls[1].native, .granted)
        try show(calls[2].native, .denied)
        try launch(calls[3].native)

        var left: [String] { calls.filter { $0.native.engine != nil || $0.native.connection != nil }.map(\.name) }
        let deadline = Date(timeIntervalSinceNow: 60)
        while !left.isEmpty, Date() < deadline { runMainThread(for: 0.1) }

        XCTAssertEqual(left, [])
    }

    private func call(
        _ native: NativeCalls,
        _ permissions: CallPermissionStatus,
        onClosed: @escaping () -> Void = {}
    ) -> IosCall {
        IosCall(
            target: CallTargetIncoming(roomId: "room-7"),
            dependencies: FakeCallDependencies(),
            settings: ConferenceSettings(websocketUrl: ""),
            nativeCalls: native,
            permissions: FakePermissions(permissions),
            onClosed: onClosed
        )
    }

    private func show(_ native: ForgetfulNativeCalls, _ permissions: CallPermissionStatus) throws {
        try autoreleasepool {
            let call = call(native, permissions)
            let window = try TestWindow(root: call.controller)
            runMainThread(for: 0.5)
            XCTAssertNotNil(native.connection)
            XCTAssertNotNil(native.engine)
            call.close()
            window.close()
        }
    }

    /// As the app does: over another screen, and closed by the call itself.
    private func launch(_ native: ForgetfulNativeCalls) throws {
        try autoreleasepool {
            let home = UIViewController()
            let window = try TestWindow(root: home)
            var hangUp: (() -> Void)?
            let launcher = IosCallLauncher(
                presenter: { home },
                createCall: { [unowned self] _, onClosed in
                    hangUp = { onClosed() }
                    return call(native, .granted) { onClosed() }
                },
                keepAwake: { _ in },
                animated: false
            )
            launcher.join(roomId: "room-7")
            runMainThread(for: 0.5)
            XCTAssertNotNil(native.engine)
            hangUp?()
            hangUp = nil
            awaitUntil("the call left") { home.presentedViewController == nil }
            window.close()
        }
    }

    private func runMainThread(for seconds: TimeInterval) {
        RunLoop.current.run(until: Date(timeIntervalSinceNow: seconds))
    }
}
