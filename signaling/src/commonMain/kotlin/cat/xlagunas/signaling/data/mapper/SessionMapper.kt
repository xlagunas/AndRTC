package cat.xlagunas.signaling.data.mapper

import cat.xlagunas.signaling.data.SessionDto
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.Session
import dev.zacsweers.metro.Inject
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Inject
class SessionMapper(private val json: Json) {
    fun convertSession(jsonSession: String): Session {
        return UserSession(jsonSession)
    }

    fun serializeSession(session: Session): String {
        return json.encodeToString(SessionDto(session.getId()))
    }
}
