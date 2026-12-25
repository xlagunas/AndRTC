import os
import Shared
import WebRTC

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "WebRtcPeer")

/// The connection with one peer. It is also its delegate, because the connection does not keep the delegate alive.
final class WebRtcPeer: NSObject, Peer {
    /// Set as soon as it is created: it needs this object first.
    var connection: RTCPeerConnection!

    private let peerId: String
    private let onIceCandidate: (IceCandidate) -> Void
    private let onStatusChanged: (PeerStatus) -> Void
    private let lock = NSLock()
    private var remoteVideo: WebRtcVideo?

    init(
        peerId: String,
        onIceCandidate: @escaping (IceCandidate) -> Void,
        onStatusChanged: @escaping (PeerStatus) -> Void
    ) {
        self.peerId = peerId
        self.onIceCandidate = onIceCandidate
        self.onStatusChanged = onStatusChanged
    }

    func send(video: LocalVideo?, audio: LocalAudio?) {
        let tracks = [(video as? CameraVideo)?.track, (audio as? MicrophoneAudio)?.track] as [RTCMediaStreamTrack?]
        for track in tracks.compactMap({ $0 }) where connection.add(track, streamIds: [WebRtcPeerEngine.streamId]) == nil {
            log.error("A track is not sent to \(self.peerId, privacy: .public)")
        }
    }

    /// Sending the own video already makes a place for the remote one. Without a camera there is none until the
    /// negotiation, and the delegate shows it.
    func showVideoOn(video: RemoteVideo) {
        guard let video = video as? WebRtcVideo else { return }
        lock.withLock { remoteVideo = video }
        if let transceiver = connection.transceivers.first(where: { $0.mediaType == .video }) {
            show(transceiver.receiver)
        }
    }

    private func show(_ receiver: RTCRtpReceiver) {
        guard let track = receiver.track as? RTCVideoTrack else { return }
        lock.withLock { remoteVideo }?.show(track)
    }

    func createOffer(request: MediaRequest, onCreated: @escaping (Sdp) -> Void) {
        connection.offer(for: Self.constraints(request)) { [self] in created($0, $1, onCreated) }
    }

    func createAnswer(request: MediaRequest, onCreated: @escaping (Sdp) -> Void) {
        connection.answer(for: Self.constraints(request)) { [self] in created($0, $1, onCreated) }
    }

    private func created(_ description: RTCSessionDescription?, _ error: Error?, _ onCreated: (Sdp) -> Void) {
        guard let description else { return failed("creating a description", error) }
        onCreated(Sdp(type: description.type.shared, description: description.sdp))
    }

    func setLocalDescription(sdp: Sdp) {
        connection.setLocalDescription(sdp.webRtc) { [self] error in
            if let error { failed("setting the local description", error) }
        }
    }

    func setRemoteDescription(sdp: Sdp, onSet: @escaping () -> Void) {
        connection.setRemoteDescription(sdp.webRtc) { [self] error in
            if let error { failed("setting the remote description", error) } else { onSet() }
        }
    }

    func addIceCandidate(candidate: IceCandidate) {
        let candidate = RTCIceCandidate(sdp: candidate.sdp, sdpMLineIndex: candidate.sdpMLineIndex, sdpMid: candidate.sdpMid)
        connection.add(candidate) { [self] error in
            if let error { failed("adding a candidate", error) }
        }
    }

    func close() {
        connection.close()
    }

    private func failed(_ what: String, _ error: Error?) {
        let reason = error.map { "\($0)" } ?? "unknown"
        log.error("Failed \(what, privacy: .public) of \(self.peerId, privacy: .public): \(reason, privacy: .public)")
    }

    private static func constraints(_ request: MediaRequest) -> RTCMediaConstraints {
        func value(_ wanted: Bool) -> String { wanted ? kRTCMediaConstraintsValueTrue : kRTCMediaConstraintsValueFalse }
        return RTCMediaConstraints(
            mandatoryConstraints: [
                kRTCMediaConstraintsOfferToReceiveAudio: value(request.audio),
                kRTCMediaConstraintsOfferToReceiveVideo: value(request.video),
            ],
            optionalConstraints: nil
        )
    }
}

extension WebRtcPeer: RTCPeerConnectionDelegate {
    func peerConnection(_: RTCPeerConnection, didChange newState: RTCPeerConnectionState) {
        log.info("\(self.peerId, privacy: .public) is in state \(newState.rawValue)")
        switch newState {
        case .connected: onStatusChanged(.connected)
        case .disconnected: onStatusChanged(.disconnected)
        case .failed: onStatusChanged(.failed)
        case .closed: onStatusChanged(.closed)
        case .new, .connecting: break
        @unknown default: break
        }
    }

    func peerConnection(_: RTCPeerConnection, didGenerate candidate: RTCIceCandidate) {
        onIceCandidate(IceCandidate(sdpMid: candidate.sdpMid, sdpMLineIndex: candidate.sdpMLineIndex, sdp: candidate.sdp))
    }

    func peerConnection(_: RTCPeerConnection, didAdd receiver: RTCRtpReceiver, streams _: [RTCMediaStream]) {
        show(receiver)
    }

    func peerConnection(_: RTCPeerConnection, didChange _: RTCSignalingState) {}
    func peerConnection(_: RTCPeerConnection, didAdd _: RTCMediaStream) {}
    func peerConnection(_: RTCPeerConnection, didRemove _: RTCMediaStream) {}
    func peerConnectionShouldNegotiate(_: RTCPeerConnection) {}
    func peerConnection(_: RTCPeerConnection, didChange _: RTCIceConnectionState) {}
    func peerConnection(_: RTCPeerConnection, didChange _: RTCIceGatheringState) {}
    func peerConnection(_: RTCPeerConnection, didRemove _: [RTCIceCandidate]) {}
    func peerConnection(_: RTCPeerConnection, didOpen _: RTCDataChannel) {}
}

private extension Sdp {
    var webRtc: RTCSessionDescription {
        let type: RTCSdpType = switch self.type {
        case .offer: .offer
        case .pranswer: .prAnswer
        case .answer: .answer
        default: .rollback
        }
        return RTCSessionDescription(type: type, sdp: description_)
    }
}

private extension RTCSdpType {
    var shared: SdpType {
        switch self {
        case .offer: .offer
        case .prAnswer: .pranswer
        case .answer: .answer
        default: .rollback
        }
    }
}
