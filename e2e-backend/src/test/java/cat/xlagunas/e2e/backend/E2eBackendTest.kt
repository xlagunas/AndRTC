package cat.xlagunas.e2e.backend

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import assertk.assertions.startsWith
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.fixture
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.net.BindException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import javax.imageio.ImageIO

class E2eBackendTest {
    private val backend = E2eBackend()
    private val client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()

    @Before
    fun setUp() = backend.start(0)

    @After
    fun tearDown() = backend.shutdown()

    private fun call(
        method: String,
        path: String,
        body: String? = null,
        baseUrl: String = backend.url,
    ): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI(baseUrl + path))
        if (body != null) {
            builder.header("Content-Type", "application/json")
            builder.method(method, BodyPublishers.ofString(body))
        } else {
            builder.method(method, BodyPublishers.noBody())
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun requestLog(): JsonArray = Json.parseToJsonElement(call("GET", "/__requests").body()).jsonArray

    @Test
    fun givenUnknownScenario_whenSelected_then404ListingKnownNames() {
        val response = call("POST", "/__scenario/nope")

        assertThat(response.statusCode()).isEqualTo(404)
        assertThat(response.body()).contains("logged_in_contacts")
    }

    @Test
    fun givenLoggedInContacts_whenContactListRequested_thenFixtureBody() {
        call("POST", "/__scenario/logged_in_contacts")

        val response = call("GET", "/contact/list")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.body()).isEqualTo(fixture("contact/contact_list.json"))
    }

    @Test
    fun givenRequests_whenRequestLogRead_thenListsThemInOrderWithoutControlCalls() {
        call("POST", "/__scenario/logged_in_contacts")
        call("PUT", "/token/", """{"token":"t"}""")

        val log = requestLog()

        assertThat(log.size).isEqualTo(1)
        val entry = log[0].jsonObject
        assertThat(entry["method"]!!.jsonPrimitive.content).isEqualTo("PUT")
        assertThat(entry["path"]!!.jsonPrimitive.content).isEqualTo("/token/")
        assertThat(entry["body"]!!.jsonPrimitive.content).isEqualTo("""{"token":"t"}""")
    }

    @Test
    fun givenRequests_whenScenarioSelected_thenLogIsEmpty() {
        call("POST", "/__scenario/logged_in_contacts")
        call("GET", "/user/")

        call("POST", "/__scenario/empty")

        assertThat(requestLog().map { it.toString() }).isEmpty()
    }

    @Test
    fun givenNoRoute_whenRequested_then404AndLogged() {
        call("POST", "/__scenario/empty")

        val response = call("GET", "/user/")

        assertThat(response.statusCode()).isEqualTo(404)
        assertThat(requestLog().map { it.jsonObject["path"]!!.jsonPrimitive.content }).containsExactly("/user/")
    }

    @Test
    fun givenRunning_whenHealthRequested_thenOk() {
        val response = call("GET", "/__health")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.body()).isEqualTo("ok")
    }

    @Test
    fun givenLoggedInContacts_whenAcceptRoutePut_then200() {
        call("POST", "/__scenario/logged_in_contacts")

        assertThat(call("PUT", "/contact/7").statusCode()).isEqualTo(200)
        assertThat(call("POST", "/contact/7/accept").statusCode()).isEqualTo(200)
        assertThat(call("POST", "/contact/7/reject").statusCode()).isEqualTo(200)
    }

    @Test
    fun givenLoggedInContacts_whenCallCreated_thenCallFixture() {
        call("POST", "/__scenario/logged_in_contacts")

        val response = call("PUT", "/call/", "{}")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.body()).isEqualTo(fixture("call/call_created.json"))
    }

    @Test
    fun givenLoggedInContacts_whenSearching_thenSearchFixture() {
        call("POST", "/__scenario/logged_in_contacts")

        val response = call("GET", "/contact/search/jordi")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.body()).isEqualTo(fixture("contact/search_jordi.json"))
    }

    @Test
    fun givenRegisterScenario_whenUserPut_then200() {
        call("POST", "/__scenario/register")

        assertThat(call("PUT", "/user/", "{}").statusCode()).isEqualTo(200)
        assertThat(call("GET", "/contact/list").body()).isEqualTo(fixture("contact/contact_list_empty.json"))
    }

    @Test
    fun givenLoginRejected_whenAuth_then401() {
        call("POST", "/__scenario/login_rejected")

        assertThat(call("POST", "/auth", "{}").statusCode()).isEqualTo(401)
    }

    @Test
    fun givenContactsEmpty_whenListRequested_thenEmptyArray() {
        call("POST", "/__scenario/contacts_empty")

        val response = call("GET", "/contact/list")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.body()).isEqualTo(fixture("contact/contact_list_empty.json"))
        assertThat(call("POST", "/auth", "{}").statusCode()).isEqualTo(200)
    }

    @Test
    fun givenJsonRoute_whenRequested_thenContentTypeIsJson() {
        call("POST", "/__scenario/logged_in_contacts")

        val contentType = call("GET", "/contact/list").headers().firstValue("Content-Type").get()

        assertThat(contentType).startsWith("application/json")
    }

    @Test
    fun givenRequestWithoutQuery_whenRequestLogRead_thenQueryIsExplicitNull() {
        call("POST", "/__scenario/logged_in_contacts")
        call("GET", "/contact/list")

        val entry = requestLog()[0].jsonObject

        assertThat(entry.containsKey("query")).isTrue()
        assertThat(entry["query"]).isEqualTo(JsonNull)
    }

    @Test
    fun givenRequestWithQuery_whenRequestLogRead_thenQueryLogged() {
        call("POST", "/__scenario/logged_in_contacts")
        call("GET", "/contact/list?page=2")

        assertThat(requestLog()[0].jsonObject["query"]!!.jsonPrimitive.content).isEqualTo("page=2")
    }

    @Test
    fun givenNoRoute_whenRequested_thenBodyNamesTheRequest() {
        call("POST", "/__scenario/empty")

        assertThat(call("GET", "/user/").body()).isEqualTo("No route for GET /user/")
    }

    @Test
    fun givenPortInUse_whenStarted_thenFailsWithBindException() {
        val port = URI(backend.url).port

        val failure = runCatching { E2eBackend().start(port) }.exceptionOrNull()

        assertThat(generateSequence(failure) { it.cause }.any { it is BindException }).isTrue()
    }

    @Test
    fun givenManyContacts_whenListed_then200AcceptedEachWithItsPicture() {
        call("POST", "/__scenario/contacts_many")

        val contacts = Json.parseToJsonElement(call("GET", "/contact/list").body()).jsonArray.map { it.jsonObject }

        assertThat(contacts.size).isEqualTo(200)
        assertThat(contacts.first()["name"]!!.jsonPrimitive.content).isEqualTo("Contact 001")
        assertThat(contacts.last()["name"]!!.jsonPrimitive.content).isEqualTo("Contact 200")
        assertThat(contacts.map { it["status"]!!.jsonPrimitive.content }.distinct()).containsExactly("ACCEPTED")
        assertThat(contacts[6]["profilePic"]!!.jsonPrimitive.content).isEqualTo("${backend.url}/picture/7.png")
    }

    @Test
    fun givenPicture_whenRequested_thenPng() {
        val request = HttpRequest.newBuilder(URI("${backend.url}/picture/7.png")).build()

        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(response.headers().firstValue("Content-Type").get()).isEqualTo("image/png")
        assertThat(ImageIO.read(response.body()).width).isEqualTo(256)
    }

    @Test
    fun givenHost_whenStarted_thenListensThereAndPicturesPointToIt() {
        val other = E2eBackend(host = "localhost")
        other.start(0)
        try {
            assertThat(other.url).startsWith("http://localhost:")
            call("POST", "/__scenario/contacts_many", baseUrl = other.url)

            assertThat(call("GET", "/contact/list", baseUrl = other.url).body()).contains("${other.url}/picture/1.png")
        } finally {
            other.shutdown()
        }
    }

    @Test
    fun givenDisconnectRoute_whenRequested_thenServerErrorExplainsUnsupported() {
        val custom = E2eBackend(scenarios = { mapOf("d" to { routes -> routes.respondTo("GET", "/d", disconnect()) }) })
        custom.start(0)
        try {
            call("POST", "/__scenario/d", baseUrl = custom.url)

            val response = call("GET", "/d", baseUrl = custom.url)

            assertThat(response.statusCode()).isEqualTo(500)
            assertThat(response.body()).contains("not supported")
        } finally {
            custom.shutdown()
        }
    }
}
