package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** One video of the call, the own camera or a remote peer's; each platform draws it with its WebRTC view. */
interface CallVideo {
    /** Shows the video. [mediaOverlay] draws it above the other videos (the picture-in-picture). */
    @Composable
    fun Render(
        mediaOverlay: Boolean,
        modifier: Modifier,
    )
}
