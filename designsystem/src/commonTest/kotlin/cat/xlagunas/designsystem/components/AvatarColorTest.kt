package cat.xlagunas.designsystem.components

import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import cat.xlagunas.designsystem.contrast
import kotlin.test.Test

class AvatarColorTest {
    @Test
    fun givenSameKey_whenCalledTwice_thenSameColor() {
        assertThat(avatarColor("ada")).isEqualTo(avatarColor("ada"))
    }

    @Test
    fun givenKeysDifferingOnlyInCase_whenColored_thenSameColor() {
        assertThat(avatarColor("Alice")).isEqualTo(avatarColor("alice"))
    }

    @Test
    fun givenPinnedKeys_whenColored_thenMatchCrossPlatformValues() {
        assertThat(avatarColor("alice")).isEqualTo(VivAvatarPalette[7])
        assertThat(avatarColor("bob")).isEqualTo(VivAvatarPalette[4])
        assertThat(avatarColor("xlagunas")).isEqualTo(VivAvatarPalette[6])
        assertThat(avatarColor("")).isEqualTo(VivAvatarPalette[5])
    }

    @Test
    fun given100DistinctKeys_whenColored_thenAtLeast6PaletteEntriesUsed() {
        val used = (0 until 100).map { avatarColor("user$it") }.toSet()
        assertThat(used.size).isGreaterThanOrEqualTo(6)
    }

    @Test
    fun givenPalette_whenComparingWhiteText_thenEveryEntryAtLeast4_5() {
        VivAvatarPalette.forEach { color ->
            assertThat(contrast(color, Color.White), color.toString()).isGreaterThanOrEqualTo(4.5)
        }
    }
}
