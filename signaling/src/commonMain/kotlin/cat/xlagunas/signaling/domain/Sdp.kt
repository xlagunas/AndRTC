package cat.xlagunas.signaling.domain

data class Sdp(val type: SdpType, val description: String)

enum class SdpType { OFFER, PRANSWER, ANSWER, ROLLBACK }
