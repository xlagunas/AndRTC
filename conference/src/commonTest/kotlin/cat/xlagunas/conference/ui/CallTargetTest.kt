package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import kotlin.test.Test

class CallTargetTest {
    @Test
    fun givenARoomId_whenParsing_thenIncoming() {
        assertThat(callTargetFrom("room-9", null, null, null)).isEqualTo(CallTarget.Incoming("room-9"))
    }

    @Test
    fun givenRoomIdAndContact_whenParsing_thenIncomingWins() {
        assertThat(callTargetFrom("room-9", 10, "Jordi", "jordi")).isEqualTo(CallTarget.Incoming("room-9"))
    }

    @Test
    fun givenTheContactExtras_whenParsing_thenOutgoingWithNameAndUsername() {
        assertThat(callTargetFrom(null, 10, "Jordi", "jordi"))
            .isEqualTo(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi")))
    }

    @Test
    fun givenAPartialContact_whenParsing_thenNull() {
        assertThat(callTargetFrom(null, 10, "Jordi", null)).isNull()
        assertThat(callTargetFrom(null, 10, null, "jordi")).isNull()
        assertThat(callTargetFrom(null, null, "Jordi", "jordi")).isNull()
    }

    @Test
    fun givenNothing_whenParsing_thenNull() {
        assertThat(callTargetFrom(null, null, null, null)).isNull()
    }
}
