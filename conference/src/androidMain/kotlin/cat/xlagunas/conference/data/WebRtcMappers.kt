package cat.xlagunas.conference.data

import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.IceCandidate as RtcIceCandidate
import org.webrtc.SessionDescription as RtcSessionDescription

internal fun Sdp.toWebRtc(): RtcSessionDescription = RtcSessionDescription(RtcSessionDescription.Type.valueOf(type.name), description)

internal fun RtcSessionDescription.toDomain(): Sdp = Sdp(SdpType.valueOf(type.name), description)

internal fun IceCandidate.toWebRtc(): RtcIceCandidate = RtcIceCandidate(sdpMid, sdpMLineIndex, sdp)

internal fun RtcIceCandidate.toDomain(): IceCandidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)

internal fun IceServer.toWebRtc(): PeerConnection.IceServer =
    PeerConnection.IceServer.builder(urls)
        .setUsername(username.orEmpty())
        .setPassword(credential.orEmpty())
        .createIceServer()

internal fun MediaRequest.toMediaConstraints(): MediaConstraints =
    MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("offerToReceiveAudio", audio.toString()))
        mandatory.add(MediaConstraints.KeyValuePair("offerToReceiveVideo", video.toString()))
    }
