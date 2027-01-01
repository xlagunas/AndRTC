import AVFoundation
import Shared
import WebRTC
import XCTest

@testable import Viv

/// Calls between two engines of this process: everything is the real WebRTC but the camera and the signaling.
final class WebRtcPeerEngineTests: XCTestCase {
    private let video = MediaRequest(audio: false, video: true)
    private var phones: [Phone] = []

    /// One side of a call.
    private final class Phone {
        let camera: CameraSource
        let engine: WebRtcPeerEngine
        let remote: WebRtcVideo
        var localVideo: LocalVideo?
        var peer: Peer!
        private let lock = NSLock()
        private var seen: [PeerStatus] = []
        private var other: Phone?
        private var isReady = false
        private var waiting: [IceCandidate] = []

        var statuses: [PeerStatus] { lock.withLock { seen } }

        init(camera: CameraSource) {
            self.camera = camera
            engine = WebRtcPeerEngine(camera: camera)
            remote = engine.doNewRemoteVideo() as! WebRtcVideo
        }

        func open(towards other: Phone) {
            self.other = other
            localVideo = engine.openCamera()
            peer = engine.createPeer(
                peerId: "other",
                iceServers: [],
                onIceCandidate: { [weak other] in other?.receive($0) },
                onStatusChanged: { [weak self] status in self?.lock.withLock { self?.seen.append(status) } }
            )
            peer.send(video: localVideo, audio: nil)
            peer.showVideoOn(video: remote)
        }

        func applyRemote(_ sdp: Sdp) {
            peer.setRemoteDescription(sdp: sdp) { [weak self] in
                guard let self else { return }
                let queued = lock.withLock { () -> [IceCandidate] in
                    self.isReady = true
                    defer { self.waiting = [] }
                    return self.waiting
                }
                queued.forEach { self.peer.addIceCandidate(candidate: $0) }
            }
        }

        private func receive(_ candidate: IceCandidate) {
            let canAdd = lock.withLock { () -> Bool in
                if !isReady { waiting.append(candidate) }
                return isReady
            }
            if canAdd { peer.addIceCandidate(candidate: candidate) }
        }

        func hangUp() {
            peer?.close()
            peer = nil
            localVideo?.dispose()
            remote.detach()
        }
    }

    override func tearDown() {
        phones.forEach { $0.hangUp() }
        phones = []
    }

    private func phone(_ camera: CameraSource = FrameSource()) -> Phone {
        let phone = Phone(camera: camera)
        phones.append(phone)
        return phone
    }

    private func negotiate(_ caller: Phone, _ callee: Phone) {
        caller.open(towards: callee)
        callee.open(towards: caller)
        caller.peer.createOffer(request: video) { offer in
            caller.peer.setLocalDescription(sdp: offer)
            callee.applyRemote(offer)
            callee.peer.createAnswer(request: self.video) { answer in
                callee.peer.setLocalDescription(sdp: answer)
                caller.applyRemote(answer)
            }
        }
    }

    private func connect(_ caller: Phone, _ callee: Phone) {
        negotiate(caller, callee)
        awaitUntil("both connected") { caller.statuses.contains(.connected) && callee.statuses.contains(.connected) }
    }

    private func framesArriving(at phone: Phone) -> FrameCounter {
        let counter = FrameCounter()
        awaitUntil("there is a remote track") { phone.remote.track != nil }
        phone.remote.track?.add(counter)
        return counter
    }

    func test_givenTwoEngines_whenNegotiated_thenBothReportConnected() {
        let caller = phone()
        let callee = phone()

        negotiate(caller, callee)

        awaitUntil("both connected") { !caller.statuses.isEmpty && !callee.statuses.isEmpty }
        XCTAssertEqual(caller.statuses, [.connected])
        XCTAssertEqual(callee.statuses, [.connected])
    }

    func test_givenConnectedPeers_whenTheCameraSends_thenTheOtherSideRendersFrames() {
        let caller = phone()
        let callee = phone()
        connect(caller, callee)

        let atCallee = framesArriving(at: callee)
        let atCaller = framesArriving(at: caller)

        awaitUntil("10 frames on each side") { atCallee.count >= 10 && atCaller.count >= 10 }
        XCTAssertGreaterThan(try XCTUnwrap(atCallee.lastLuma), 100)
    }

    func test_givenConnectedPeers_whenTheCameraIsTurnedOffAndOn_thenTheFramesAreBlackMeanwhile() {
        let caller = phone()
        let callee = phone()
        connect(caller, callee)
        let frames = framesArriving(at: callee)
        awaitUntil("light frames") { (frames.lastLuma ?? 0) > 100 }

        caller.localVideo?.setEnabled(enabled: false)
        awaitUntil("black frames") { (frames.lastLuma ?? 255) < 30 }

        caller.localVideo?.setEnabled(enabled: true)
        awaitUntil("light frames again") { (frames.lastLuma ?? 0) > 100 }
    }

    func test_givenConnectedPeers_whenOneCloses_thenTheOtherIsDisconnectedOrFailed() {
        let caller = phone()
        let callee = phone()
        connect(caller, callee)

        caller.hangUp()

        awaitUntil("the loss is noticed", timeout: 20) {
            callee.statuses.contains(.disconnected) || callee.statuses.contains(.failed) || callee.statuses.contains(.closed)
        }
    }

    func test_givenNoCamera_whenOpened_thenIsNilAndTheOtherVideoStillArrives() {
        let caller = phone(NoCamera())
        let callee = phone()

        connect(caller, callee)

        XCTAssertNil(caller.localVideo)
        let frames = framesArriving(at: caller)
        awaitUntil("10 frames") { frames.count >= 10 }
    }

    func test_givenNoCameraInTheOneCalled_whenConnected_thenItSeesTheCaller() {
        let caller = phone()
        let callee = phone(NoCamera())

        connect(caller, callee)

        let frames = framesArriving(at: callee)
        awaitUntil("10 frames") { frames.count >= 10 }
    }

    func test_givenInvalidRemoteDescription_whenSet_thenOnSetIsNotCalled() {
        let caller = phone()
        caller.open(towards: phone())
        let isSet = expectation(description: "set")
        isSet.isInverted = true

        caller.peer.setRemoteDescription(sdp: Sdp(type: .offer, description: "not an sdp")) { isSet.fulfill() }

        wait(for: [isSet], timeout: 1)
    }

    func test_givenAFinishedCall_whenAnotherStarts_thenItConnectsToo() {
        let first = (phone(), phone())
        connect(first.0, first.1)
        first.0.hangUp()
        first.1.hangUp()

        let second = (phone(), phone())
        connect(second.0, second.1)

        let frames = framesArriving(at: second.1)
        awaitUntil("10 frames") { frames.count >= 10 }
    }

    // MARK: The views of a video

    private final class SizeWatcher: NSObject, RTCVideoViewDelegate {
        private(set) var sizes: [CGSize] = []
        func videoView(_: RTCVideoRenderer, didChangeVideoSize size: CGSize) { sizes.append(size) }
    }

    private func watch(_ view: UIView) -> SizeWatcher {
        let watcher = SizeWatcher()
        (view as! CallVideoContainer).renderer.delegate = watcher
        return watcher
    }

    func test_givenAReleasedView_whenFramesArrive_thenItGetsNone() {
        let camera = FrameSource()
        let phone = phone(camera)
        phone.localVideo = phone.engine.openCamera()
        let ownVideo = phone.engine.localVideo as! IosCallVideo
        let released = ownVideo.makeView()
        let kept = ownVideo.makeView()
        let releasedSizes = watch(released)
        let keptSizes = watch(kept)
        let first = CGSize(width: 320, height: 240)
        awaitUntil("both show it") { releasedSizes.sizes == [first] && keptSizes.sizes == [first] }

        ownVideo.releaseView(view: released)
        camera.resize(width: 640, height: 480)

        awaitUntil("the other goes on") { keptSizes.sizes == [first, CGSize(width: 640, height: 480)] }
        XCTAssertEqual(releasedSizes.sizes, [first])
    }

    func test_givenOwnVideo_whenTheCameraIsFlipped_thenOnlyTheFrontOneIsMirrored() {
        let phone = phone()
        phone.localVideo = phone.engine.openCamera()
        let view = (phone.engine.localVideo as! IosCallVideo).makeView() as! CallVideoContainer
        awaitUntil("mirrored") { view.renderer.transform.a == -1 }

        phone.localVideo?.switchCamera()

        awaitUntil("not mirrored") { view.renderer.transform.a == 1 }
    }

    // MARK: Audio

    func test_givenMicrophone_whenOpened_thenItIsSentAndTheSessionIsForAVideoCall() {
        let phone = phone()
        let microphone = phone.engine.openMicrophone()
        let peer = phone.engine.createPeer(peerId: "other", iceServers: [], onIceCandidate: { _ in }, onStatusChanged: { _ in })
        let created = expectation(description: "offer")
        var offer: Sdp?

        peer?.send(video: nil, audio: microphone)
        peer?.createOffer(request: MediaRequest(audio: true, video: true)) {
            offer = $0
            created.fulfill()
        }

        wait(for: [created], timeout: 5)
        XCTAssertTrue(offer?.description_.contains("a=msid:VIV_STREAM") == true)
        awaitUntil("the session is active") { RTCAudioSession.sharedInstance().isActive }
        XCTAssertEqual(AVAudioSession.sharedInstance().category, .playAndRecord)
        XCTAssertEqual(AVAudioSession.sharedInstance().mode, .videoChat)

        peer?.close()
        microphone?.dispose()

        awaitUntil("the session is closed") { !RTCAudioSession.sharedInstance().isActive }
    }
}
