package cat.xlagunas.conference.video

/**
 * One video of the call, the own camera or a remote peer's. A plain handle that only its platform's
 * WebRTC knows how to draw, so any UI can show it; the Compose screens do with [CallVideoView].
 */
interface CallVideo
