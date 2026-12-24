package cat.xlagunas.e2e.backend

import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.RouteTable
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put

object Scenarios {
    private const val MANY_CONTACTS = 200

    fun all(baseUrl: () -> String): Map<String, (RouteTable) -> Unit> =
        mapOf(
            "logged_in_contacts" to { routes ->
                routes.authenticatedUser()
                routes.contactList("contact/contact_list.json")
                routes.contactActions()
            },
            "contacts_empty" to { routes ->
                routes.authenticatedUser()
                routes.contactList("contact/contact_list_empty.json")
            },
            // To measure how smooth a long list is.
            "contacts_many" to { routes ->
                routes.authenticatedUser()
                routes.respondTo("GET", "/contact/list", FakeResponse(body = manyContacts(baseUrl()), json = true))
                routes.contactActions()
            },
            "register" to { routes ->
                routes.respondTo("PUT", "/user/", ok())
                routes.contactList("contact/contact_list_empty.json")
            },
            "login_rejected" to { routes ->
                routes.respondTo("POST", "/auth", httpError(401))
                routes.contactList("contact/contact_list_empty.json")
            },
            "google_known_user" to { routes ->
                routes.socialNonce()
                routes.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))
                routes.authenticatedUser()
                routes.contactList("contact/contact_list_empty.json")
            },
            "google_new_user" to { routes ->
                routes.socialNonce()
                routes.respondTo("POST", "/auth/social", ok("user/social_registration_required.json"))
                routes.respondTo("POST", "/auth/social/register", ok("user/social_authenticated.json"))
                routes.authenticatedUser()
                routes.contactList("contact/contact_list_empty.json")
            },
            "google_link" to { routes ->
                routes.socialNonce()
                routes.respondTo("POST", "/user/identities", FakeResponse(code = 204))
                routes.authenticatedUser()
                routes.contactList("contact/contact_list_empty.json")
            },
            "empty" to { },
        )

    private fun manyContacts(baseUrl: String): String =
        buildJsonArray {
            for (id in 1..MANY_CONTACTS) {
                val number = id.toString().padStart(3, '0')
                addJsonObject {
                    put("id", id)
                    put("username", "contact$number")
                    put("name", "Contact $number")
                    put("email", "contact$number@example.com")
                    put("profilePic", "$baseUrl/picture/$id.png")
                    put("status", "ACCEPTED")
                }
            }
        }.toString()

    private fun RouteTable.authenticatedUser() {
        respondTo("POST", "/auth", ok("user/auth_token.json"))
        respondTo("GET", "/user/", ok("user/user_anna.json"))
        respondTo("PUT", "/token/", ok())
    }

    private fun RouteTable.socialNonce() {
        respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))
    }

    private fun RouteTable.contactList(fixture: String) {
        respondTo("GET", "/contact/list", ok(fixture))
    }

    private fun RouteTable.contactActions() {
        respondTo("GET", "/contact/search/.*", ok("contact/search_jordi.json"))
        respondTo("PUT", "/contact/\\d+", ok())
        respondTo("POST", "/contact/\\d+/accept", ok())
        respondTo("POST", "/contact/\\d+/reject", ok())
        respondTo("PUT", "/call/", ok("call/call_created.json"))
        respondTo("GET", "/call/ice-servers", ok("call/ice_servers.json"))
    }
}
