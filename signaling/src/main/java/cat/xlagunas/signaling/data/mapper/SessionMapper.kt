package cat.xlagunas.signaling.data.mapper

import cat.xlagunas.signaling.data.SessionDto
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.Session
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class SessionMapper
    @Inject
    constructor(private val json: Json) {
        fun convertSession(jsonSession: String): Session {
            return UserSession(jsonSession)
        }

        fun serializeSession(session: Session): String {
            return json.encodeToString(SessionDto(session.getId()))
        }
    }
