package cat.xlagunas.signaling.domain

data class IceCandidate(val sdpMid: String?, val sdpMLineIndex: Int, val sdp: String)
