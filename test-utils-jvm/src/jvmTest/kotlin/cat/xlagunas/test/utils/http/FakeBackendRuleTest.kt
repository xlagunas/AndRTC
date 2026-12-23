package cat.xlagunas.test.utils.http

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** On the JVM [FakeBackend] is a JUnit rule; its behaviour is covered by `FakeBackendTest` in common code. */
class FakeBackendRuleTest {
    @get:Rule
    val backend = FakeBackend()

    private fun request(
        target: FakeBackend,
        path: String,
    ): Int =
        HttpClient(target.engine) { expectSuccess = false }.use { client ->
            runBlocking { client.get(target.url + path).status.value }
        }

    @Test
    fun givenBackendAsRule_whenRequested_thenAnswers() {
        backend.respondTo("GET", "/user/", ok())

        assertThat(request(backend, "/user/")).isEqualTo(200)
    }

    @Test
    fun givenUnstubbedRequest_whenRuleFinishes_thenRuleFails() {
        val other = FakeBackend()
        val statement =
            object : Statement() {
                override fun evaluate() {
                    request(other, "/nope/")
                }
            }

        assertFailure { other.apply(statement, Description.EMPTY).evaluate() }
            .isInstanceOf<AssertionError>()
            .messageContains("GET /nope/")
    }
}
