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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.components.VivCallControlBar
import cat.xlagunas.designsystem.components.VivCallControlLabels
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.call_calling
import cat.xlagunas.resources.call_camera
import cat.xlagunas.resources.call_connecting
import cat.xlagunas.resources.call_failed
import cat.xlagunas.resources.call_flip_camera
import cat.xlagunas.resources.call_hang_up
import cat.xlagunas.resources.call_mic
import cat.xlagunas.resources.call_no_answer
import cat.xlagunas.resources.call_off
import cat.xlagunas.resources.call_on
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/** How long the failed or unanswered call message shows before the screen closes. */
internal const val CALL_FAILED_MESSAGE_MS = 2_500L

/**
 * The call screen of [viewModel], with the WebRTC renderers embedded. Calls [onClose] when the
 * call ends: at once when hung up or when the peer left, after [CALL_FAILED_MESSAGE_MS] when it failed
 * or nobody answered.
 */
@Composable
internal fun CallScreen(
    viewModel: ConferenceViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val elapsed by viewModel.elapsed.collectAsStateWithLifecycle()
    val participants by viewModel.remoteParticipants.collectAsStateWithLifecycle()
    val localVideo by viewModel.localVideo.collectAsStateWithLifecycle()
    val phase = state.phase
    CloseWhenEnded(phase, onClose)
    // As CallScreenContent lays them out: no remote video while ringing.
    val shownRemotes = if (phase is CallPhase.InCall) participants.size else 0
    val localOverlaps = conferenceLayout(shownRemotes).localOverlaps
    CallScreenContent(
        state = state,
        elapsed = formatElapsed(elapsed),
        remoteCount = participants.size,
        texts = callScreenTexts(),
        localVideo = { modifier ->
            val video = localVideo
            // Not composed while the camera is off: as a media overlay the SurfaceView would draw over
            // the camera-off cover. Keyed on the overlap, which a SurfaceView only reads when attached.
            if (video is LocalVideoState.Ready && state.cameraOn) {
                key(localOverlaps) {
                    VideoRenderer(video.sink, viewModel.getEGLContext(), mediaOverlay = localOverlaps, modifier)
                }
            }
        },
        remoteVideo = { index, modifier ->
            participants.getOrNull(index)?.let { participant ->
                key(participant.sessionId) {
                    VideoRenderer(participant.videoSink, viewModel.getEGLContext(), mediaOverlay = false, modifier)
                }
            }
        },
        onToggleControls = viewModel::toggleControls,
        onToggleMic = viewModel::toggleMicrophone,
        onToggleCamera = viewModel::toggleCamera,
        onFlipCamera = viewModel::flipCamera,
        onHangUp = viewModel::hangUp,
    )
}

/** Calls [onClose] once [phase] is ended: after [CALL_FAILED_MESSAGE_MS] when there is a message to read. */
@Composable
internal fun CloseWhenEnded(
    phase: CallPhase,
    onClose: () -> Unit,
) {
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(phase) {
        if (phase is CallPhase.Ended) {
            if (phase.reason == EndReason.Failed || phase.reason == EndReason.NoAnswer) delay(CALL_FAILED_MESSAGE_MS)
            currentOnClose()
        }
    }
}

/**
 * A [SurfaceViewRenderer] showing [sink], released when it leaves the composition. [mediaOverlay]
 * draws it above the other renderers (the picture-in-picture); Compose clipping does not apply to it.
 */
@Composable
private fun VideoRenderer(
    sink: ProxyVideoSink,
    eglContext: EglBase.Context,
    mediaOverlay: Boolean,
    modifier: Modifier,
) {
    AndroidView(
        factory = { context ->
            SurfaceViewRenderer(context).apply {
                init(eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setZOrderMediaOverlay(mediaOverlay)
            }
        },
        modifier = modifier,
        update = { renderer -> sink.setTarget(renderer) },
        onRelease = { renderer ->
            // A renderer that replaced this one may already be the target.
            sink.clearTarget(renderer)
            renderer.release()
        },
    )
}

/** The call screen copy, resolved by the host (Robolectric cannot read this module's resources). */
@Immutable
internal data class CallScreenTexts(
    val calling: String,
    val connecting: String,
    val failed: String,
    val noAnswer: String,
    val controls: VivCallControlLabels,
)

/** [CallScreenTexts] from this module's string resources. */
@Composable
internal fun callScreenTexts(): CallScreenTexts =
    CallScreenTexts(
        calling = stringResource(Res.string.call_calling),
        connecting = stringResource(Res.string.call_connecting),
        failed = stringResource(Res.string.call_failed),
        noAnswer = stringResource(Res.string.call_no_answer),
        controls =
            VivCallControlLabels(
                mic = stringResource(Res.string.call_mic),
                camera = stringResource(Res.string.call_camera),
                flipCamera = stringResource(Res.string.call_flip_camera),
                hangUp = stringResource(Res.string.call_hang_up),
                on = stringResource(Res.string.call_on),
                off = stringResource(Res.string.call_off),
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
                when (phase.reason) {
                    EndReason.Failed -> CallFailed(texts.failed)
                    EndReason.NoAnswer -> CallFailed(texts.noAnswer)
                    EndReason.HungUp, EndReason.PeerLeft -> Unit
                }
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

/** Why the call did not happen, centred on the dark background; the host closes the screen. */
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
