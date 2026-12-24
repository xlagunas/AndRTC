package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.xlagunas.designsystem.theme.VivTheme
import coil3.compose.AsyncImage

/** Avatar background colours; every entry has a contrast of at least 4.5 with white text. */
val VivAvatarPalette: List<Color> =
    listOf(
        Color(0xFF0E7490),
        Color(0xFF1D4ED8),
        Color(0xFF6D28D9),
        Color(0xFFBE185D),
        Color(0xFFB45309),
        Color(0xFF047857),
        Color(0xFF4338CA),
        Color(0xFFA21CAF),
    )

/**
 * Deterministic colour for [key]: FNV-1a over the UTF-8 bytes of the lower-cased key, so it is the
 * same on every platform (unlike `String.hashCode`).
 */
fun avatarColor(key: String): Color {
    var hash = 0x811C9DC5u
    for (b in key.lowercase().encodeToByteArray()) hash = (hash xor b.toUByte().toUInt()) * 0x01000193u
    return VivAvatarPalette[(hash % VivAvatarPalette.size.toUInt()).toInt()]
}

/**
 * Up to two upper-cased initials: the first code point of each of the first two words of [name], or
 * the first code point of [fallbackKey] when [name] is blank. Empty when both are blank.
 */
fun initials(
    name: String,
    fallbackKey: String,
): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val source = if (words.isEmpty()) listOfNotNull(fallbackKey.trim().ifEmpty { null }) else words.take(2)
    return source.joinToString("") { firstCodePoint(it).uppercase() }
}

private fun firstCodePoint(word: String): String =
    if (word.length > 1 && word[0].isHighSurrogate()) {
        word.substring(
            0,
            2,
        )
    } else {
        word.substring(0, 1)
    }

/** [value] when it is a picture that can be downloaded, only `https`; null otherwise. */
internal fun pictureUrl(value: String?): String? = value?.takeIf { it.startsWith("https://") }

/**
 * Circle with the initials of [name] on a colour derived from [key], and the picture at [imageUrl] over
 * them once it is loaded. Without a picture, or when it cannot be downloaded, the initials stay.
 * Decorative: it has no semantics of its own.
 */
@Composable
fun VivAvatar(
    name: String,
    key: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    imageUrl: String? = null,
) {
    Box(
        modifier = modifier.clearAndSetSemantics {}.size(size).clip(CircleShape).background(avatarColor(key)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials(name, key),
            color = Color.White,
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge,
        )
        pictureUrl(imageUrl)?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Preview
@Composable
private fun VivAvatarPreviewLight() {
    VivTheme(darkTheme = false) { Surface { AvatarPreviewRow() } }
}

@Preview
@Composable
private fun VivAvatarPreviewDark() {
    VivTheme(darkTheme = true) { Surface { AvatarPreviewRow() } }
}

@Composable
private fun AvatarPreviewRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VivAvatar("Ada Lovelace", "ada")
        VivAvatar("bob", "bob", size = 56.dp)
    }
}
