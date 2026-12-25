import Shared
import WebRTC

/// The `PeerEngine` of iOS. It lasts one call.
final class WebRtcPeerEngine: PeerEngine {
    static let streamId = "VIV_STREAM"
    private static let videoTrackId = "VIDEO_TRACK_ID"
    private static let audioTrackId = "AUDIO_TRACK_ID"

    private let camera: CameraSource
    private let ownVideo = WebRtcVideo()
    private let factory = RTCPeerConnectionFactory(
        encoderFactory: RTCDefaultVideoEncoderFactory(),
        decoderFactory: RTCDefaultVideoDecoderFactory()
    )

    init(camera: CameraSource = DeviceCamera()) {
        self.camera = camera
    }

    var localVideo: CallVideo { ownVideo }

    func openCamera() -> LocalVideo? {
        let source = factory.videoSource()
        guard camera.start(delegate: source) else { return nil }
        let track = factory.videoTrack(with: source, trackId: Self.videoTrackId)
        return CameraVideo(track: track, source: source, camera: camera, ownVideo: ownVideo)
    }

    func openMicrophone() -> LocalAudio? {
        MicrophoneAudio(track: factory.audioTrack(withTrackId: Self.audioTrackId))
    }

    func doNewRemoteVideo() -> RemoteVideo { WebRtcVideo() }

    func createPeer(
        peerId: String,
        iceServers: [IceServer],
        onIceCandidate: @escaping (IceCandidate) -> Void,
        onStatusChanged: @escaping (PeerStatus) -> Void
    ) -> Peer? {
        let peer = WebRtcPeer(peerId: peerId, onIceCandidate: onIceCandidate, onStatusChanged: onStatusChanged)
        guard let connection = factory.peerConnection(
            with: Self.configuration(iceServers),
            constraints: RTCMediaConstraints(mandatoryConstraints: nil, optionalConstraints: nil),
            delegate: peer
        ) else { return nil }
        peer.connection = connection
        return peer
    }

    /// The same as on Android (`provideRTCConfiguration`).
    private static func configuration(_ iceServers: [IceServer]) -> RTCConfiguration {
        let configuration = RTCConfiguration()
        configuration.iceServers = iceServers.map {
            RTCIceServer(urlStrings: $0.urls, username: $0.username, credential: $0.credential)
        }
        configuration.sdpSemantics = .unifiedPlan
        configuration.bundlePolicy = .maxBundle
        configuration.rtcpMuxPolicy = .require
        configuration.continualGatheringPolicy = .gatherContinually
        configuration.tcpCandidatePolicy = .disabled
        configuration.keyType = .ECDSA
        return configuration
    }
}
