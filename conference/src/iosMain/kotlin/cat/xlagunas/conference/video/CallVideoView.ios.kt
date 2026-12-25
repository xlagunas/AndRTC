package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView

private const val PICTURE_IN_PICTURE_RADIUS = 16.0

/**
 * The view that the video makes. Touches go to Compose, which shows and hides the controls. UIKit stacks the
 * views in the order of the screen, so [mediaOverlay] only rounds it: Compose clips do not reach native views.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun CallVideoView(
    video: CallVideo,
    mediaOverlay: Boolean,
    modifier: Modifier,
) {
    val iosVideo = video as IosCallVideo
    key(iosVideo) {
        UIKitView(
            factory = {
                iosVideo.makeView().apply {
                    if (mediaOverlay) {
                        layer.cornerRadius = PICTURE_IN_PICTURE_RADIUS
                        clipsToBounds = true
                    }
                }
            },
            modifier = modifier,
            onRelease = iosVideo::releaseView,
            properties = UIKitInteropProperties(interactionMode = null),
        )
    }
}
