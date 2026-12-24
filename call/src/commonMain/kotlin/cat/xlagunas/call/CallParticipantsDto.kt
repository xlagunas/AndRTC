package cat.xlagunas.call

import kotlinx.serialization.Serializable

@Serializable
data class CallParticipantsDto(
    val participants: List<CallParticipantDto>,
)

@Serializable
data class CallParticipantDto(
    val id: Long,
)
