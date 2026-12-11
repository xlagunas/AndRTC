package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme

/** Texts for [VivCallControlBar]: button descriptions and the on/off state announced for the toggles. */
@Immutable
data class VivCallControlLabels(
    val mic: String,
    val camera: String,
    val flipCamera: String,
    val hangUp: String,
    val on: String,
    val off: String,
)

/**
 * Always-dark in-call bar with microphone, camera, flip-camera and hang-up buttons.
 * [hangUpModifier] is applied to the hang-up button, for example to give it a test tag.
 */
@Composable
fun VivCallControlBar(
    micOn: Boolean,
    cameraOn: Boolean,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onHangUp: () -> Unit,
    labels: VivCallControlLabels,
    modifier: Modifier = Modifier,
    hangUpModifier: Modifier = Modifier,
) {
    VivTheme(darkTheme = true) {
        val colors = VivTheme.colors
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(30.dp),
            color = colors.callBarContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallToggle(
                    on = micOn,
                    onIcon = VivIcons.Mic,
                    offIcon = VivIcons.MicOff,
                    label = labels.mic,
                    labels = labels,
                    onToggle = onToggleMic,
                )
                CallToggle(
                    on = cameraOn,
                    onIcon = VivIcons.Videocam,
                    offIcon = VivIcons.VideocamOff,
                    label = labels.camera,
                    labels = labels,
                    onToggle = onToggleCamera,
                )
                CallButton(
                    background = colors.onCallBar.copy(alpha = 0.12f),
                    modifier = Modifier.clickable(role = Role.Button, onClick = onFlipCamera),
                ) {
                    Icon(VivIcons.FlipCamera, labels.flipCamera, Modifier.size(24.dp), tint = colors.onCallBar)
                }
                CallButton(
                    background = colors.rec,
                    modifier = hangUpModifier.clickable(role = Role.Button, onClick = onHangUp),
                ) {
                    Icon(VivIcons.CallEnd, labels.hangUp, Modifier.size(24.dp), tint = colors.onRec)
                }
            }
        }
    }
}

@Composable
private fun CallToggle(
    on: Boolean,
    onIcon: ImageVector,
    offIcon: ImageVector,
    label: String,
    labels: VivCallControlLabels,
    onToggle: () -> Unit,
) {
    val colors = VivTheme.colors
    CallButton(
        background = if (on) colors.onCallBar.copy(alpha = 0.12f) else colors.onCallBar.copy(alpha = 0.9f),
        modifier =
            Modifier
                .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
                .semantics {
                    contentDescription = label
                    stateDescription = if (on) labels.on else labels.off
                },
    ) {
        Icon(
            imageVector = if (on) onIcon else offIcon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (on) colors.onCallBar else colors.callBarContainer,
        )
    }
}

/** 56dp circular button surface; the size also satisfies the 48dp touch target. */
@Composable
private fun CallButton(
    background: Color,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.size(56.dp).clip(CircleShape).background(background).then(modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Preview
@Composable
private fun VivCallControlBarPreviewLight() {
    VivTheme(darkTheme = false) { CallControlBarPreviewContent() }
}

@Preview
@Composable
private fun VivCallControlBarPreviewDark() {
    VivTheme(darkTheme = true) { CallControlBarPreviewContent() }
}

@Composable
private fun CallControlBarPreviewContent() {
    VivCallControlBar(
        micOn = true,
        cameraOn = false,
        onToggleMic = {},
        onToggleCamera = {},
        onFlipCamera = {},
        onHangUp = {},
        labels = VivCallControlLabels("Microphone", "Camera", "Flip camera", "Hang up", "On", "Off"),
    )
}
