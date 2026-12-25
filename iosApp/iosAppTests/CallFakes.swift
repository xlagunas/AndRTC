import Shared
import UIKit
import XCTest

@testable import Viv

/// Counts its views.
final class FakeVideo: RemoteVideo, IosCallVideo {
    private(set) var made: [UIView] = []
    private(set) var released: [UIView] = []

    /// The views on screen now.
    var shown: [UIView] { made.filter { view in !released.contains { $0 === view } } }

    func makeView() -> UIView {
        let view = UIView()
        made.append(view)
        return view
    }

    func releaseView(view: UIView) { released.append(view) }
    func detach() {}
}

final class FakeLocalMedia: LocalVideo, LocalAudio {
    private(set) var isDisposed = false
    func setEnabled(enabled _: Bool) {}
    func switchCamera() {}
    func dispose() { isDisposed = true }
}

final class FakePeer: Peer {
    let onStatusChanged: (PeerStatus) -> Void
    private(set) var isClosed = false

    init(onStatusChanged: @escaping (PeerStatus) -> Void) { self.onStatusChanged = onStatusChanged }

    func send(video _: LocalVideo?, audio _: LocalAudio?) {}
    func showVideoOn(video _: RemoteVideo) {}
    func createOffer(request _: MediaRequest, onCreated _: @escaping (Sdp) -> Void) {}
    func createAnswer(request _: MediaRequest, onCreated _: @escaping (Sdp) -> Void) {}
    func setLocalDescription(sdp _: Sdp) {}
    func setRemoteDescription(sdp _: Sdp, onSet _: @escaping () -> Void) {}
    func addIceCandidate(candidate _: IceCandidate) {}
    func close() { isClosed = true }
}

final class FakeEngine: PeerEngine {
    let ownVideo = FakeVideo()
    let camera = FakeLocalMedia()
    let microphone = FakeLocalMedia()
    private(set) var cameraOpenings = 0
    private(set) var remoteVideos: [FakeVideo] = []
    private(set) var peers: [FakePeer] = []

    var localVideo: CallVideo { ownVideo }

    func openCamera() -> LocalVideo? {
        cameraOpenings += 1
        return camera
    }

    func openMicrophone() -> LocalAudio? { microphone }

    func doNewRemoteVideo() -> RemoteVideo {
        let video = FakeVideo()
        remoteVideos.append(video)
        return video
    }

    func createPeer(
        peerId _: String,
        iceServers _: [IceServer],
        onIceCandidate _: @escaping (IceCandidate) -> Void,
        onStatusChanged: @escaping (PeerStatus) -> Void
    ) -> Peer? {
        let peer = FakePeer(onStatusChanged: onStatusChanged)
        peers.append(peer)
        return peer
    }
}

/// Always connected.
final class FakeConnection: SignalingConnection {
    private final class Entry: SignalingConnectionSubscription {
        let event: String
        let listener: (String) -> Void
        var isCancelled = false

        init(event: String, listener: @escaping (String) -> Void) {
            self.event = event
            self.listener = listener
        }

        func cancel() { isCancelled = true }
    }

    private let lock = NSLock()
    private var entries: [Entry] = []
    private var rooms: [String] = []
    private(set) var isDisconnected = false
    let id: String? = "me"

    var joinedRooms: [String] { lock.withLock { rooms } }

    func isListened(_ event: String) -> Bool { lock.withLock { entries.contains { $0.event == event } } }

    func receive(_ event: String, _ data: String) {
        lock.withLock { entries.filter { $0.event == event && !$0.isCancelled } }.forEach { $0.listener(data) }
    }

    func connect() {}
    func disconnect() { isDisconnected = true }

    func emit(event: String, data: String) {
        if event == "JOIN_ROOM" { lock.withLock { rooms.append(data) } }
    }

    func on(event: String, listener: @escaping (String) -> Void) -> SignalingConnectionSubscription {
        let entry = Entry(event: event, listener: listener)
        lock.withLock { entries.append(entry) }
        return entry
    }

    func onConnected(listener _: @escaping () -> Void) {}
}

final class FakeNativeCalls: NativeCalls {
    let engine = FakeEngine()
    let connection = FakeConnection()
    func peerEngine() -> PeerEngine { engine }
    func signalingConnection(url _: String) -> SignalingConnection { connection }
}

final class FakePermissions: CallPermissions {
    var current: CallPermissionStatus

    init(_ current: CallPermissionStatus) { self.current = current }

    func status() -> CallPermissionStatus { current }
    func request(completionHandler: @escaping (Error?) -> Void) { completionHandler(nil) }
    func openSettings() {}
}

/// A backend that always creates the call.
final class FakeCallDependencies: IosConferenceDependencies, CallRepository, IceServerRepository {
    func callRepository() -> CallRepository { self }
    func iceServerRepository() -> IceServerRepository { self }

    func coroutineDispatchers() -> CoreCoroutineDispatchers { IosAppModule().provideCoroutineDispatchers() }

    func createCall(contacts _: [KotlinLong], completionHandler: @escaping (Call?, Error?) -> Void) {
        completionHandler(Call(id: "room-1"), nil)
    }

    func acceptCall(callId _: Int64, completionHandler: @escaping (Error?) -> Void) { completionHandler(nil) }
    func rejectCall(callId _: Int64, completionHandler: @escaping (Error?) -> Void) { completionHandler(nil) }
    func getIceServers(completionHandler: @escaping ([IceServer]?, Error?) -> Void) { completionHandler([], nil) }
}

/// A window over the one of the app that hosts the tests.
final class TestWindow {
    let window: UIWindow

    init(root: UIViewController) throws {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        window = UIWindow(windowScene: try XCTUnwrap(scenes.first))
        window.rootViewController = root
        window.makeKeyAndVisible()
    }

    func close() {
        window.rootViewController = nil
        window.isHidden = true
    }
}
