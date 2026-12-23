package cat.xlagunas.contact.ui.add

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SearchResultStatusTest {
    @Test
    fun givenNone_whenStatus_thenAdd() {
        assertThat(searchResultStatus("NONE")).isEqualTo(SearchResultStatus.Add)
    }

    @Test
    fun givenRequested_whenStatus_thenSent() {
        assertThat(searchResultStatus("REQUESTED")).isEqualTo(SearchResultStatus.Sent)
    }

    @Test
    fun givenAccepted_whenStatus_thenAlreadyContact() {
        assertThat(searchResultStatus("ACCEPTED")).isEqualTo(SearchResultStatus.AlreadyContact)
    }

    @Test
    fun givenPending_whenStatus_thenAlreadyContact() {
        assertThat(searchResultStatus("PENDING")).isEqualTo(SearchResultStatus.AlreadyContact)
    }

    @Test
    fun givenUnknown_whenStatus_thenAlreadyContact() {
        assertThat(searchResultStatus("BLOCKED")).isEqualTo(SearchResultStatus.AlreadyContact)
    }
}
