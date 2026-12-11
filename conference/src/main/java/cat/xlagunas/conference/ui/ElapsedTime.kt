package cat.xlagunas.conference.ui

import kotlin.time.Duration

/** Call duration as `mm:ss`, or `h:mm:ss` from one hour on. Negative durations read as zero. */
internal fun formatElapsed(elapsed: Duration): String {
    val totalSeconds = elapsed.inWholeSeconds.coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val minutesAndSeconds = "${minutes.twoDigits()}:${seconds.twoDigits()}"
    return if (hours > 0) "$hours:$minutesAndSeconds" else minutesAndSeconds
}

private fun Long.twoDigits(): String = toString().padStart(2, '0')
