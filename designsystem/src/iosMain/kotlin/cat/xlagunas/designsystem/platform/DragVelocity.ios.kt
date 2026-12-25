package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi

/**
 * Makes a drag end with the velocity of the finger on the screen. Call it once, before showing any screen.
 *
 * Compose 1.13.0 measures it on iOS relative to the element under the finger. When that element moves with
 * the finger, like a sheet, a finger that slows down seems to go the other way, and a sheet dragged almost
 * out of the screen springs back. The common code expects positions on the screen
 * (`originalEventPosition`), but `IosVelocityTracker` still uses the local ones. The older code, behind
 * these two flags, corrects local positions itself. Remove this when `VivSheetIosTest` passes without it.
 */
@OptIn(ExperimentalFoundationApi::class)
fun useScreenPositionsForDragVelocity() {
    ComposeFoundationFlags.isDragNodeOffsetDoubleCountingFixEnabled = false
    ComposeFoundationFlags.isDraggableVelocityTrackerFixEnabled = false
}
