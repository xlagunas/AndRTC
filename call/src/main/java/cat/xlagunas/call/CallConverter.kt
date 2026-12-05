package cat.xlagunas.call

import javax.inject.Inject

class CallConverter
    @Inject
    constructor() {
        fun toCallParticipantsDto(friendParticipantsList: List<Long>): CallParticipantsDto {
            return CallParticipantsDto(friendParticipantsList.map(this::toCallParticipantDto).toList())
        }

        private fun toCallParticipantDto(friendParticipantId: Long): CallParticipantDto {
            return CallParticipantDto(friendParticipantId)
        }

        fun toCall(callDto: CallDto): Call {
            return Call(callDto.roomId)
        }
    }
