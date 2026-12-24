package cat.xlagunas.viv.call

import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.message.AppMessages
import kotlin.test.Test

class CallsUnavailableTest {
    @Test
    fun givenCallsUnavailable_whenStart_thenPostsTheMessage() {
        val appMessages = AppMessages()

        CallsUnavailable(appMessages).start(7, "Jordi", "jordi", null)

        assertThat(appMessages.pending.value).isEqualTo(AppMessage.CallsUnavailable)
    }
}
