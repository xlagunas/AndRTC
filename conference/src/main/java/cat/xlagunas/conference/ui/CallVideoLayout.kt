package cat.xlagunas.conference.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private val PIP_WIDTH = 112.dp
private val PIP_HEIGHT = 160.dp
private val PIP_PADDING = 16.dp
private val PIP_SHAPE = RoundedCornerShape(16.dp)
private val TILE_GAP = 1.dp

/**
 * Places the videos with [conferenceLayout]: each remote fills its cell (fractions of this box).
 * When the local video overlaps a remote one it is drawn as a rounded picture-in-picture at the
 * top right instead of the layout's own cell; otherwise it takes its cell, or is not shown when
 * the grid is full.
 */
@Composable
internal fun CallVideoLayout(
    remoteCount: Int,
    localVideo: @Composable (Modifier) -> Unit,
    remoteVideo: @Composable (index: Int, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = conferenceLayout(remoteCount)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val gap = if (layout.remotes.size > 1) TILE_GAP else 0.dp

        fun cellModifier(cell: Cell): Modifier =
            Modifier
                .offset(x = maxWidth * cell.left, y = maxHeight * cell.top)
                .size(width = maxWidth * cell.width, height = maxHeight * cell.height)
                .padding(gap)

        layout.remotes.forEachIndexed { index, cell ->
            Box(cellModifier(cell)) { remoteVideo(index, Modifier.fillMaxSize()) }
        }
        val localCell = layout.local
        when {
            localCell == null -> Unit
            layout.localOverlaps ->
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(PIP_PADDING)
                        .size(width = PIP_WIDTH, height = PIP_HEIGHT)
                        .clip(PIP_SHAPE),
                ) { localVideo(Modifier.fillMaxSize()) }
            else -> Box(cellModifier(localCell)) { localVideo(Modifier.fillMaxSize()) }
        }
    }
}
