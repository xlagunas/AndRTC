package cat.xlagunas.conference.ui

import kotlin.math.ceil
import kotlin.math.sqrt

/** A rectangle of the conference screen, in fractions (0..1) of its width and height. */
data class Cell(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Where each video goes. [remotes] follows the order of the remote participants; [local] is
 * null when the local video is hidden. [localOverlaps] is true when the local video is drawn as a
 * picture-in-picture over a remote one.
 */
data class ConferenceLayout(
    val remotes: List<Cell>,
    val local: Cell?,
    val localOverlaps: Boolean,
)

private val FULL_SCREEN = Cell(0f, 0f, 1f, 1f)
private const val PIP_SIZE = 0.3f
private val PICTURE_IN_PICTURE = Cell(1f - PIP_SIZE, 1f - PIP_SIZE, PIP_SIZE, PIP_SIZE)

/**
 * Lays out the local video and [remoteCount] remote videos:
 * - 0 remotes: local full screen.
 * - 1 remote: remote full screen, local as a 30% picture-in-picture.
 * - 2 remotes: remotes side by side, local as a picture-in-picture.
 * - 3 or more: a grid of `ceil(sqrt(n))` columns; the local video takes the first spare cell
 *   (the fourth cell of a 2×2 grid with 3 remotes) and is hidden when the grid is full (4 remotes).
 */
fun conferenceLayout(remoteCount: Int): ConferenceLayout {
    require(remoteCount >= 0) { "remoteCount must not be negative: $remoteCount" }
    return when (remoteCount) {
        0 -> ConferenceLayout(remotes = emptyList(), local = FULL_SCREEN, localOverlaps = false)
        1 -> ConferenceLayout(remotes = listOf(FULL_SCREEN), local = PICTURE_IN_PICTURE, localOverlaps = true)
        2 ->
            ConferenceLayout(
                remotes = listOf(Cell(0f, 0f, 0.5f, 1f), Cell(0.5f, 0f, 0.5f, 1f)),
                local = PICTURE_IN_PICTURE,
                localOverlaps = true,
            )
        else -> gridLayout(remoteCount)
    }
}

private fun gridLayout(remoteCount: Int): ConferenceLayout {
    val columns = ceil(sqrt(remoteCount.toDouble())).toInt()
    val rows = (remoteCount + columns - 1) / columns

    fun cell(index: Int) =
        Cell(
            left = (index % columns).toFloat() / columns,
            top = (index / columns).toFloat() / rows,
            width = 1f / columns,
            height = 1f / rows,
        )
    return ConferenceLayout(
        remotes = List(remoteCount, ::cell),
        local = if (remoteCount < columns * rows) cell(remoteCount) else null,
        localOverlaps = false,
    )
}
