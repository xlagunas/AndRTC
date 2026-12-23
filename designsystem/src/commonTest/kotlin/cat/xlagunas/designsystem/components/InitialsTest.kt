package cat.xlagunas.designsystem.components

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class InitialsTest {
    @Test
    fun givenTwoWords_whenInitials_thenFirstLettersUpperCased() {
        assertThat(initials("Ada Lovelace", "k")).isEqualTo("AL")
        assertThat(initials("ada lovelace", "k")).isEqualTo("AL")
    }

    @Test
    fun givenExtraWhitespaceAndManyWords_whenInitials_thenFirstTwoWordsOnly() {
        assertThat(initials("  Ada   Byron  King ", "k")).isEqualTo("AB")
    }

    @Test
    fun givenSingleWord_whenInitials_thenOneLetter() {
        assertThat(initials("Ada", "k")).isEqualTo("A")
    }

    @Test
    fun givenBlankName_whenInitials_thenFallbackKeyInitial() {
        assertThat(initials("", "ada")).isEqualTo("A")
    }

    @Test
    fun givenBlankNameAndKey_whenInitials_thenEmpty() {
        assertThat(initials("   ", "")).isEqualTo("")
    }

    @Test
    fun givenSurrogatePair_whenInitials_thenNeverSplit() {
        val result = initials("😀 Smile", "k")
        assertThat(result).isEqualTo("😀S")
        assertThat(result.length).isEqualTo(3)
    }
}
