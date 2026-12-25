import Foundation
import Shared

/// What the shared code cannot have on iOS, because the libraries are Swift packages.
final class IosNativeCalls: NativeCalls {
    func peerEngine() -> PeerEngine { WebRtcPeerEngine() }

    func signalingConnection(url: String) -> SignalingConnection {
        guard let url = URL(string: url) else { fatalError("Not a URL: \(url)") }
        return SocketIOConnection(url: url)
    }
}
