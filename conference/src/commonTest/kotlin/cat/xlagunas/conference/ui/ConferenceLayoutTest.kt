package cat.xlagunas.conference.ui

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

class ConferenceLayoutTest {
    private val fullScreen = Cell(0f, 0f, 1f, 1f)
    private val pictureInPicture = Cell(0.7f, 0.7f, 0.3f, 0.3f)

    @Test
    fun givenNoRemotes_whenLayout_thenLocalIsFullScreen() {
        val layout = conferenceLayout(0)

        assertThat(layout).isEqualTo(ConferenceLayout(remotes = emptyList(), local = fullScreen, localOverlaps = false))
    }

    @Test
    fun givenOneRemote_whenLayout_thenRemoteIsFullScreenAndLocalIsAThirtyPercentPictureInPicture() {
        val layout = conferenceLayout(1)

        assertThat(layout.remotes).containsExactly(fullScreen)
        assertThat(layout.local).isEqualTo(pictureInPicture)
        assertThat(layout.localOverlaps).isTrue()
    }

    @Test
    fun givenTwoRemotes_whenLayout_thenRemotesAreSideBySideAndLocalIsAPictureInPicture() {
        val layout = conferenceLayout(2)

        assertThat(layout.remotes).containsExactly(Cell(0f, 0f, 0.5f, 1f), Cell(0.5f, 0f, 0.5f, 1f))
        assertThat(layout.local).isEqualTo(pictureInPicture)
        assertThat(layout.localOverlaps).isTrue()
    }

    @Test
    fun givenThreeRemotes_whenLayout_thenTwoByTwoGridWithLocalInTheFourthCell() {
        val layout = conferenceLayout(3)

        assertThat(layout.remotes).containsExactly(
            Cell(0f, 0f, 0.5f, 0.5f),
            Cell(0.5f, 0f, 0.5f, 0.5f),
            Cell(0f, 0.5f, 0.5f, 0.5f),
        )
        assertThat(layout.local).isEqualTo(Cell(0.5f, 0.5f, 0.5f, 0.5f))
        assertThat(layout.localOverlaps).isFalse()
    }

    @Test
    fun givenFourRemotes_whenLayout_thenTwoByTwoGridAndLocalIsHidden() {
        val layout = conferenceLayout(4)

        assertThat(layout.remotes).containsExactly(
            Cell(0f, 0f, 0.5f, 0.5f),
            Cell(0.5f, 0f, 0.5f, 0.5f),
            Cell(0f, 0.5f, 0.5f, 0.5f),
            Cell(0.5f, 0.5f, 0.5f, 0.5f),
        )
        assertThat(layout.local).isNull()
    }

    @Test
    fun givenFiveRemotes_whenLayout_thenThreeByTwoGridWithLocalInTheSpareCell() {
        val layout = conferenceLayout(5)
        val third = 1f / 3

        assertThat(layout.remotes).containsExactly(
            Cell(0f, 0f, third, 0.5f),
            Cell(third, 0f, third, 0.5f),
            Cell(2 * third, 0f, third, 0.5f),
            Cell(0f, 0.5f, third, 0.5f),
            Cell(third, 0.5f, third, 0.5f),
        )
        assertThat(layout.local).isEqualTo(Cell(2 * third, 0.5f, third, 0.5f))
    }

    @Test
    fun givenANegativeCount_whenLayout_thenItFails() {
        assertFailure { conferenceLayout(-1) }.isInstanceOf(IllegalArgumentException::class)
    }
}
