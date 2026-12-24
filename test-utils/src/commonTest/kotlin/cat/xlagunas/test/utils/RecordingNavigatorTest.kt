package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class RecordingNavigatorTest {
    @Test
    fun givenNavigatorCalls_whenRecorded_thenInOrder() {
        val navigator = RecordingNavigator()

        navigator.navigateToProfile()
        navigator.startCall(5L, "Anna", "anna", "https://example.com/anna.png")

        assertThat(navigator.calls.values).containsExactly(
            NavigationCall.ToProfile,
            NavigationCall.StartCall(5L, "Anna", "anna", "https://example.com/anna.png"),
        )
    }
}
