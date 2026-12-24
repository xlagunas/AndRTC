package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.brand.VivMark
import cat.xlagunas.designsystem.platform.VivTopBar
import cat.xlagunas.designsystem.theme.VivTheme

/** Home screen top bar: the Viv mark, the [title] and the user's avatar as the profile entry point. */
@Composable
fun VivHomeTopBar(
    title: String,
    userName: String,
    userKey: String,
    onAvatarClick: () -> Unit,
    avatarContentDescription: String,
    modifier: Modifier = Modifier,
    avatarButtonModifier: Modifier = Modifier,
    userImageUrl: String? = null,
) {
    VivTopBar(
        title = title,
        modifier = modifier,
        navigationIcon = { VivMark(Modifier.padding(start = 12.dp).size(28.dp)) },
        actions = {
            IconButton(
                onClick = onAvatarClick,
                modifier = avatarButtonModifier.semantics { contentDescription = avatarContentDescription },
            ) {
                VivAvatar(userName, userKey, size = 28.dp, imageUrl = userImageUrl)
            }
        },
    )
}

@Preview
@Composable
private fun VivHomeTopBarPreviewLight() {
    VivTheme(darkTheme = false) { VivHomeTopBar("Viv", "Xavi Lagunas", "xlagunas", {}, "Open profile") }
}

@Preview
@Composable
private fun VivHomeTopBarPreviewDark() {
    VivTheme(darkTheme = true) { VivHomeTopBar("Viv", "Xavi Lagunas", "xlagunas", {}, "Open profile") }
}
