package cat.xlagunas.core.message

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class AppMessagesTest {
    private val messages = AppMessages()

    @Test
    fun givenNoMessage_whenCreated_thenNothingPending() {
        assertThat(messages.pending.value).isNull()
    }

    @Test
    fun givenMessage_whenPosted_thenPending() {
        messages.post(AppMessage.WelcomeBack("anna"))

        assertThat(messages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
    }

    @Test
    fun givenPendingMessage_whenConsumed_thenNothingPending() {
        messages.post(AppMessage.WelcomeBack("anna"))

        messages.consume(AppMessage.WelcomeBack("anna"))

        assertThat(messages.pending.value).isNull()
    }

    @Test
    fun givenNewerMessagePosted_whenStaleMessageConsumed_thenNewerStaysPending() {
        messages.post(AppMessage.WelcomeBack("anna"))
        messages.post(AppMessage.WelcomeBack("jordi"))

        messages.consume(AppMessage.WelcomeBack("anna"))

        assertThat(messages.pending.value).isEqualTo(AppMessage.WelcomeBack("jordi"))
    }
}
