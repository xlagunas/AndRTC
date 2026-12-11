package cat.xlagunas.conference.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cat.xlagunas.conference.R
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.components.VivCallControlBar
import cat.xlagunas.designsystem.components.VivCallControlLabels
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme

/** The call screen copy, resolved by the host (Robolectric cannot read this module's resources). */
@Immutable
internal data class CallScreenTexts(
    val calling: String,
    val connecting: String,
    val failed: String,
    val controls: VivCallControlLabels,
)

/** [CallScreenTexts] from this module's string resources. */
@Composable
internal fun callScreenTexts(): CallScreenTexts =
    CallScreenTexts(
        calling = stringResource(R.string.call_calling),
        connecting = stringResource(R.string.call_connecting),
        failed = stringResource(R.string.call_failed),
        controls =
            VivCallControlLabels(
                mic = stringResource(R.string.call_mic),
                camera = stringResource(R.string.call_camera),
                flipCamera = stringResource(R.string.call_flip_camera),
                hangUp = stringResource(R.string.call_hang_up),
                on = stringResource(R.string.call_on),
                off = stringResource(R.string.call_off),
            ),
    )

/**
 * The always-dark call screen for [state]. The videos come in as slots ([localVideo], and
 * [remoteVideo] for each of the [remoteCount] remote participants) so the host embeds the WebRTC
 * renderers and tests draw placeholders. Tapping the video calls [onToggleControls].
 * [animateRecDot] = false stops the ringing pulse, whose infinite animation never idles in tests.
 */
@Composable
internal fun CallScreenContent(
    state: CallUiState,
    elapsed: String,
    remoteCount: Int,
    texts: CallScreenTexts,
    localVideo: @Composable (Modifier) -> Unit,
    remoteVideo: @Composable (index: Int, Modifier) -> Unit,
    onToggleControls: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier,
    animateRecDot: Boolean = true,
) {
    VivTheme(darkTheme = true) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .semantics { testTagsAsResourceId = true }
                    .testTag("call_screen"),
        ) {
            val phase = state.phase
            if (phase is CallPhase.Ended) {
                if (phase.reason == EndReason.Failed) CallFailed(texts.failed)
                return@Box
            }
            val ringing = phase !is CallPhase.InCall
            val local: @Composable (Modifier) -> Unit = { slotModifier ->
                LocalVideo(cameraOn = state.cameraOn, video = localVideo, modifier = slotModifier)
            }
            CallVideoLayout(
                remoteCount = if (ringing) 0 else remoteCount,
                localVideo = local,
                remoteVideo = remoteVideo,
                modifier =
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleControls,
                        ).testTag("call_video"),
            )
            if (ringing) {
                RingingOverlay(state = state, texts = texts, animateRecDot = animateRecDot)
            }
            AnimatedVisibility(
                visible = state.controlsVisible,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    if (!ringing) {
                        ElapsedTimer(elapsed, Modifier.align(Alignment.TopStart).padding(16.dp))
                    }
                    VivCallControlBar(
                        micOn = state.micOn,
                        cameraOn = state.cameraOn,
                        onToggleMic = onToggleMic,
                        onToggleCamera = onToggleCamera,
                        onFlipCamera = onFlipCamera,
                        onHangUp = onHangUp,
                        labels = texts.controls,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
                                .fillMaxWidth()
                                .testTag("call_controls"),
                        hangUpModifier = Modifier.testTag("call_hang_up_button"),
                    )
                }
            }
        }
    }
}

/** The local video, covered by a dark surface with a camera-off icon while the camera is off. */
@Composable
private fun LocalVideo(
    cameraOn: Boolean,
    video: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    Box(modifier) {
        video(Modifier.fillMaxSize())
        if (!cameraOn) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = VivIcons.VideocamOff,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Over the own camera while the call rings: viewfinder corners, the contact and the status. */
@Composable
private fun RingingOverlay(
    state: CallUiState,
    texts: CallScreenTexts,
    animateRecDot: Boolean,
) {
    val onVideo = VivTheme.colors.onCallBar
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.6f),
                    0.45f to Color.Black.copy(alpha = 0.15f),
                    1f to Color.Black.copy(alpha = 0.5f),
                ),
            ).safeDrawingPadding(),
    ) {
        ViewfinderCorners(Modifier.fillMaxSize().padding(16.dp))
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = 32.dp, end = 32.dp, top = 72.dp)
                    .testTag("call_ringing"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val contact = state.contact
            if (contact != null) {
                VivAvatar(name = contact.name, key = contact.username, size = 96.dp)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onVideo,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RecDot(pulsing = true, animate = animateRecDot)
                Text(
                    text = if (contact == null) texts.connecting else texts.calling,
                    style = MaterialTheme.typography.bodyLarge,
                    color = onVideo.copy(alpha = 0.8f),
                    modifier = Modifier.testTag("call_status"),
                )
            }
        }
    }
}

/** Static rec dot and elapsed time in a translucent pill. */
@Composable
private fun ElapsedTimer(
    elapsed: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .background(VivTheme.colors.callBarContainer, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RecDot(pulsing = false)
        Text(
            text = elapsed,
            style = MaterialTheme.typography.labelLarge,
            color = VivTheme.colors.onCallBar,
            modifier = Modifier.testTag("call_elapsed"),
        )
    }
}

/** Why the call could not start, centred on the dark background; the host closes the screen. */
@Composable
private fun CallFailed(message: String) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("call_failed"),
        )
    }
}
