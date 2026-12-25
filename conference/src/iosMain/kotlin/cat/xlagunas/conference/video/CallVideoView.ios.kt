package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import platform.UIKit.UIView
import platform.objc.objc_removeAssociatedObjects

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
            onRelease = {
                iosVideo.releaseView(it)
                forgetComposition(it)
            },
            properties = UIKitInteropProperties(interactionMode = null),
        )
    }
}

/**
 * Compose 1.13 wraps [view] in two others, and the outer one holds the whole composition as an associated object, and the
 * composition holds the wrapper: without this no call screen, nor anything that it uses, is ever freed. The wrapper
 * is not used again. `CallMemoryTests` tells whether a newer Compose still needs it.
 */
private fun forgetComposition(view: UIView) {
    view.superview?.superview?.let(::objc_removeAssociatedObjects)
}
