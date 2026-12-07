package cat.xlagunas.designsystem.components

import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import org.junit.Test
import kotlin.math.pow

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
            assertThat(contrastWithWhite(color), color.toString()).isGreaterThanOrEqualTo(4.5)
        }
    }

    private fun contrastWithWhite(c: Color): Double {
        fun lin(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        val l = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
        return 1.05 / (l + 0.05)
    }
}
