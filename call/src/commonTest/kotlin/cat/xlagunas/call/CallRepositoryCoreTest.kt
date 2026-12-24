package cat.xlagunas.call

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class CallRepositoryCoreTest {
    private val backend = FakeBackend()
    private val repository =
        CallRepositoryImpl(CallApi(HttpClientFactory.ktorClient(backend.engine, backend.url)), CallConverter())

    @Test
    fun givenContacts_whenCreateCall_thenSendsParticipantsAndReturnsTheRoom() =
        backend.wrap {
            runTest {
                backend.respondTo("PUT", "/call/", ok("call/call_created.json"))

                val call = repository.createCall(listOf(2, 5))

                assertThat(call).isEqualTo(Call("room-1"))
                val request = backend.awaitRequest()
                assertThat(request.method).isEqualTo("PUT")
                assertThat(request.path).isEqualTo("/call/")
                assertThat(request.body).isEqualTo("""{"participants":[{"id":2},{"id":5}]}""")
            }
        }

    @Test
    fun givenUnauthorized_whenCreateCall_thenFails() = assertCreateCallFails(httpError(401))

    @Test
    fun givenForbidden_whenCreateCall_thenFails() = assertCreateCallFails(httpError(403))

    @Test
    fun givenNotFound_whenCreateCall_thenFails() = assertCreateCallFails(httpError(404))

    @Test
    fun givenServerError_whenCreateCall_thenFails() = assertCreateCallFails(httpError(500))

    @Test
    fun givenDisconnect_whenCreateCall_thenFails() = assertCreateCallFails(disconnect())

    @Test
    fun givenMalformedBody_whenCreateCall_thenFails() = assertCreateCallFails(malformedJson())

    private fun assertCreateCallFails(response: FakeResponse) =
        backend.wrap {
            runTest {
                backend.respondTo("PUT", "/call/", response)

                assertThat(runCatching { repository.createCall(listOf(2)) }.isFailure).isTrue()
            }
        }
}
