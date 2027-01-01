package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shows [video] with its native WebRTC view. [mediaOverlay] draws it above the other videos (the picture-in-picture). */
@Composable
internal expect fun CallVideoView(
    video: CallVideo,
    mediaOverlay: Boolean,
    modifier: Modifier,
)
