import Shared
import UIKit
import WebRTC

/// One video of the call, the own camera or a peer's. Any number of views can show it, before or after its track
/// is known. Its state lives on the main thread.
final class WebRtcVideo: RemoteVideo, IosCallVideo {
    private(set) var track: RTCVideoTrack?
    private var isMirrored = false
    private var views: [CallVideoContainer] = []

    /// From any thread. `isMirrored` is only how it is shown here, like in a mirror: the others see it as it is.
    func show(_ track: RTCVideoTrack, isMirrored: Bool = false) {
        DispatchQueue.main.async { [self] in
            views.forEach { self.track?.remove($0.renderer) }
            self.track = track
            views.forEach { track.add($0.renderer) }
            mirror(isMirrored)
        }
    }

    func setMirrored(_ isMirrored: Bool) {
        DispatchQueue.main.async { [self] in mirror(isMirrored) }
    }

    /// Always later, never at once: it keeps the order with `show` whatever the threads are.
    func detach() {
        DispatchQueue.main.async { [self] in
            views.forEach { track?.remove($0.renderer) }
            track = nil
        }
    }

    func makeView() -> UIView {
        let view = CallVideoContainer()
        view.isMirrored = isMirrored
        views.append(view)
        track?.add(view.renderer)
        return view
    }

    func releaseView(view: UIView) {
        guard let index = views.firstIndex(where: { $0 === view }) else { return }
        track?.remove(views.remove(at: index).renderer)
    }

    private func mirror(_ isMirrored: Bool) {
        self.isMirrored = isMirrored
        views.forEach { $0.isMirrored = isMirrored }
    }
}

/// Fills itself with a video. The mirroring is inside, so whoever shows this view can move and resize it.
final class CallVideoContainer: UIView {
    let renderer = RTCMTLVideoView(frame: .zero)

    var isMirrored = false {
        didSet { renderer.transform = isMirrored ? CGAffineTransform(scaleX: -1, y: 1) : .identity }
    }

    init() {
        super.init(frame: .zero)
        renderer.videoContentMode = .scaleAspectFill
        clipsToBounds = true
        addSubview(renderer)
    }

    @available(*, unavailable)
    required init?(coder _: NSCoder) { fatalError("Not used") }

    override func layoutSubviews() {
        super.layoutSubviews()
        // Not the frame, which is not defined for a view with a transform.
        renderer.bounds = bounds
        renderer.center = CGPoint(x: bounds.midX, y: bounds.midY)
    }
}
