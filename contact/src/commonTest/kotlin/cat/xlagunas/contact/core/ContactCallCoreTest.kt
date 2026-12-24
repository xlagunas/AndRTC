package cat.xlagunas.contact.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import kotlin.test.Test

class ContactCallCoreTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private lateinit var harness: ContactCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = ContactCoreHarness(backend, rule)
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenFriends_whenCreateCall_thenStartsCallToFirstFriend() =
        coreTest {
            harness.contactViewModel().createCall(listOf(jordi, marta))

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.StartCall(10, "Jordi", "jordi", jordi.image))
            assertThat(backend.requests).isEmpty()
        }

    @Test
    fun givenOneFriend_whenCreateCall_thenStartsCallToIt() =
        coreTest {
            harness.contactViewModel().createCall(listOf(marta))

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.StartCall(11, "Marta", "marta", ""))
            assertThat(backend.requests).isEmpty()
        }

    @Test
    fun givenFriendWithPicture_whenCallClicked_thenStartCallCarriesIt() =
        coreTest {
            harness.contactViewModel().createCall(listOf(jordi))

            assertThat(harness.navigator.calls.values)
                .containsExactly(NavigationCall.StartCall(10, "Jordi", "jordi", "https://example.com/jordi.png"))
        }

    @Test
    fun givenNoFriends_whenCreateCall_thenNoNavigation() =
        coreTest {
            harness.contactViewModel().createCall(emptyList())

            assertThat(harness.navigator.calls.values).isEmpty()
            assertThat(backend.requests).isEmpty()
        }
}
