package cat.xlagunas.e2e.backend

import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ReceivedRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receiveText
import io.ktor.server.request.uri
import io.ktor.server.response.respondText

internal suspend fun ApplicationCall.toReceivedRequest(): ReceivedRequest =
    ReceivedRequest(
        method = request.httpMethod.value,
        path = request.uri.substringBefore('?'),
        query = request.uri.substringAfter('?', "").ifEmpty { null },
        headers = request.headers.entries().associate { it.key to it.value },
        body = receiveText(),
    )

internal suspend fun ApplicationCall.respondFake(response: FakeResponse) {
    if (response.disconnect || response.gate != null) {
        respondText("FakeResponse with disconnect/gate is not supported by e2e-backend", status = HttpStatusCode.InternalServerError)
        return
    }
    respondText(
        response.body,
        if (response.json) ContentType.Application.Json else ContentType.Text.Plain,
        HttpStatusCode.fromValue(response.code),
    )
}
