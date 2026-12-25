import AVFoundation
import os
import Shared
import WebRTC

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "CallAudio")

/// The sound of a video call: the speaker, unless there are headphones, wired or Bluetooth.
enum CallAudio {
    static func activate() {
        let configuration = RTCAudioSessionConfiguration.webRTC()
        configuration.category = AVAudioSession.Category.playAndRecord.rawValue
        configuration.mode = AVAudioSession.Mode.videoChat.rawValue
        configuration.categoryOptions = [.allowBluetooth]
        // WebRTC sets it again by itself, for example after an interruption.
        RTCAudioSessionConfiguration.setWebRTC(configuration)
        withSession("activated") { try $0.setConfiguration(configuration, active: true) }
    }

    /// Lets the music of the other apps go on.
    static func deactivate() {
        withSession("deactivated") { try $0.setActive(false) }
    }

    private static func withSession(_ change: String, _ body: (RTCAudioSession) throws -> Void) {
        let session = RTCAudioSession.sharedInstance()
        session.lockForConfiguration()
        defer { session.unlockForConfiguration() }
        do {
            try body(session)
        } catch {
            log.error("The audio session was not \(change, privacy: .public): \(error, privacy: .public)")
        }
    }
}

/// The microphone and the track that every peer is sent. The audio session of the call lasts as long as it does.
final class MicrophoneAudio: LocalAudio {
    let track: RTCAudioTrack

    init(track: RTCAudioTrack) {
        self.track = track
        CallAudio.activate()
    }

    func setEnabled(enabled: Bool) {
        track.isEnabled = enabled
    }

    func dispose() {
        CallAudio.deactivate()
    }
}
