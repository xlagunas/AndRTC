import Shared
import UIKit
import XCTest

@testable import Viv

/// The real call screen, with its native video views, over a fake WebRTC and a fake server.
final class IosCallTests: XCTestCase {
    private let native = FakeNativeCalls()
    private var testWindow: TestWindow?
    private var call: IosCall?

    override func tearDown() {
        call?.close()
        testWindow?.close()
    }

    @discardableResult
    private func open(_ target: CallTarget, permissions: CallPermissions = FakePermissions(.granted)) throws -> IosCall {
        let call = IosCall(
            target: target,
            dependencies: FakeCallDependencies(),
            settings: ConferenceSettings(websocketUrl: "http://signaling.test"),
            nativeCalls: native,
            permissions: permissions,
            onClosed: {}
        )
        self.call = call
        testWindow = try TestWindow(root: call.controller)
        return call
    }

    private var ownVideo: FakeVideo { native.engine.ownVideo }

    private func connectAPeer() {
        awaitUntil("listening") { self.native.connection.isListened("NEW_USER") }
        native.connection.receive("NEW_USER", "jordi")
        awaitUntil("there is a peer") { !self.native.engine.peers.isEmpty }
        native.engine.peers[0].onStatusChanged(.connected)
    }

    func test_givenPermissions_whenOpened_thenJoinsTheRoomAndShowsTheOwnVideoOnce() throws {
        try open(CallTargetIncoming(roomId: "room-7"))

        awaitUntil("in the room") { self.native.connection.joinedRooms == ["room-7"] }
        awaitUntil("the own video fills the screen") {
            self.ownVideo.shown.first.map { $0.window != nil && $0.bounds.width > 300 } == true
        }
        XCTAssertEqual(native.engine.cameraOpenings, 1)
        XCTAssertEqual(ownVideo.made.count, 1)
        XCTAssertEqual(ownVideo.shown[0].layer.cornerRadius, 0)
    }

    func test_givenContact_whenCalled_thenJoinsTheRoomOfTheNewCall() throws {
        try open(CallTargetOutgoing(contact: CallContact(id: 7, name: "Jordi", username: "jordi", imageUrl: nil)))

        awaitUntil("in the room") { self.native.connection.joinedRooms == ["room-1"] }
    }

    func test_givenInCall_whenThePeerConnects_thenTheirVideoFillsTheScreenAndTheOwnOneIsSmallAndRounded() throws {
        try open(CallTargetIncoming(roomId: "room-7"))
        awaitUntil("the own video") { self.ownVideo.shown.count == 1 }

        connectAPeer()

        let remote = { self.native.engine.remoteVideos.first?.shown.first }
        awaitUntil("the remote video") { (remote()?.bounds.width ?? 0) > 300 }
        awaitUntil("one small own video") {
            self.ownVideo.shown.count == 1 && self.ownVideo.shown[0].layer.cornerRadius == 16
                && (1 ..< 200).contains(self.ownVideo.shown[0].bounds.width)
        }
        XCTAssertTrue(ownVideo.shown[0].clipsToBounds)
    }

    /// The taps are for Compose, which shows and hides the controls.
    func test_givenVideo_whenTouched_thenTheNativeViewDoesNotTakeIt() throws {
        try open(CallTargetIncoming(roomId: "room-7"))
        awaitUntil("the own video") { self.ownVideo.shown.first?.window != nil }
        let video = ownVideo.shown[0]
        let window = try XCTUnwrap(video.window)

        let touched = window.hitTest(CGPoint(x: window.bounds.midX, y: window.bounds.midY), with: nil)

        XCTAssertNotNil(touched)
        XCTAssertFalse(touched === video)
    }

    func test_givenACall_whenClosed_thenEverythingIsReleased() throws {
        let call = try open(CallTargetIncoming(roomId: "room-7"))
        awaitUntil("the own video") { self.ownVideo.shown.count == 1 }
        connectAPeer()

        call.close()
        testWindow?.close()

        awaitUntil("the views are released") {
            self.ownVideo.shown.isEmpty && self.native.engine.remoteVideos.allSatisfy(\.shown.isEmpty)
        }
        XCTAssertTrue(native.engine.camera.isDisposed)
        XCTAssertTrue(native.engine.microphone.isDisposed)
        XCTAssertTrue(native.engine.peers[0].isClosed)
        XCTAssertTrue(native.connection.isDisconnected)
    }

    func test_givenPermissionsMissing_whenTheAppComesBackWithThem_thenTheCallStarts() throws {
        let permissions = FakePermissions(.denied)
        try open(CallTargetIncoming(roomId: "room-7"), permissions: permissions)
        XCTAssertEqual(native.engine.cameraOpenings, 0)

        permissions.current = .granted
        NotificationCenter.default.post(name: UIApplication.didBecomeActiveNotification, object: nil)

        awaitUntil("in the room") { self.native.connection.joinedRooms == ["room-7"] }
        XCTAssertEqual(native.engine.cameraOpenings, 1)
    }
}
