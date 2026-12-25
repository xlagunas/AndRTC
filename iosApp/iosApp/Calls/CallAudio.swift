import AVFoundation
import os
import Shared
import WebRTC

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "CallAudio")

/// The part of the audio session that a call uses.
protocol CallAudioSession: AnyObject {
    func activate() throws
    /// Only after `activate` worked.
    func deactivate() throws
}

/// The sound of a video call: the speaker, unless there are headphones, wired or Bluetooth.
final class WebRtcAudioSession: CallAudioSession {
    private let configuration: RTCAudioSessionConfiguration

    init() {
        configuration = RTCAudioSessionConfiguration.webRTC()
        configuration.category = AVAudioSession.Category.playAndRecord.rawValue
        configuration.mode = AVAudioSession.Mode.videoChat.rawValue
        configuration.categoryOptions = [.allowBluetooth]
        // WebRTC sets it again by itself, for example after an interruption.
        RTCAudioSessionConfiguration.setWebRTC(configuration)
    }

    func activate() throws {
        try locked { try $0.setConfiguration(configuration, active: true) }
    }

    /// Lets the music of the other apps go on.
    func deactivate() throws {
        try locked { try $0.setActive(false) }
    }

    private func locked(_ body: (RTCAudioSession) throws -> Void) throws {
        let session = RTCAudioSession.sharedInstance()
        session.lockForConfiguration()
        defer { session.unlockForConfiguration() }
        try body(session)
    }
}

/// The microphone and the track that every peer is sent. The audio session of the call lasts as long as it does.
final class MicrophoneAudio: LocalAudio {
    /// Changing the session blocks, so never on the main thread. One queue for every call: when one opens right after
    /// another, the session of the first is closed before.
    private static let queue = DispatchQueue(label: "dev.xlagunas.viv.call-audio", qos: .userInitiated)

    let track: RTCAudioTrack
    private let session: CallAudioSession
    /// Only used in `queue`.
    private var isActive = false

    init(track: RTCAudioTrack, session: CallAudioSession = WebRtcAudioSession()) {
        self.track = track
        self.session = session
        Self.queue.async { [self] in
            do {
                try session.activate()
                isActive = true
            } catch {
                log.error("The audio session was not activated: \(error, privacy: .public)")
            }
        }
    }

    func setEnabled(enabled: Bool) {
        track.isEnabled = enabled
    }

    func dispose() {
        Self.queue.async { [self] in
            guard isActive else { return }
            isActive = false
            do {
                try session.deactivate()
            } catch {
                log.error("The audio session was not deactivated: \(error, privacy: .public)")
            }
        }
    }
}
