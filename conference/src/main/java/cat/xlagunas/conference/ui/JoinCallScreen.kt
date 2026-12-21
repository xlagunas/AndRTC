package cat.xlagunas.conference.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivSecondaryButton
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.join_call_body
import cat.xlagunas.resources.join_call_cancel
import cat.xlagunas.resources.join_call_join
import cat.xlagunas.resources.join_call_title
import org.jetbrains.compose.resources.stringResource

/**
 * "Join call?" before a call opened from an external link: nothing starts (no camera, microphone or
 * room) until [onJoin]. [onCancel] leaves without joining.
 */
@Composable
internal fun JoinCallScreen(
    onJoin: () -> Unit,
    onCancel: () -> Unit,
) {
    JoinCallScreenContent(
        title = stringResource(Res.string.join_call_title),
        body = stringResource(Res.string.join_call_body),
        joinText = stringResource(Res.string.join_call_join),
        cancelText = stringResource(Res.string.join_call_cancel),
        onJoin = onJoin,
        onCancel = onCancel,
    )
}

/**
 * The join confirmation with its copy already resolved, always dark like the call screen. Robolectric
 * cannot read this dynamic feature module's resources, so the screenshot tests render this.
 */
@Composable
internal fun JoinCallScreenContent(
    title: String,
    body: String,
    joinText: String,
    cancelText: String,
    onJoin: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VivTheme(darkTheme = true) {
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    // Swallows touches so they never reach the call controls underneath.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { testTagsAsResourceId = true }
                    .testTag("join_call_screen")
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = VivIcons.Videocam,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = VivTheme.colors.onCallBar,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = VivTheme.colors.onCallBar,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            VivPrimaryButton(
                text = joinText,
                onClick = onJoin,
                modifier = Modifier.fillMaxWidth().testTag("join_call_join_button"),
                live = true,
            )
            Spacer(Modifier.height(12.dp))
            VivSecondaryButton(
                text = cancelText,
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().testTag("join_call_cancel_button"),
            )
        }
    }
}

@Preview
@Composable
private fun JoinCallScreenPreview() {
    JoinCallScreen(onJoin = {}, onCancel = {})
}
