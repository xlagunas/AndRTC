package cat.xlagunas.conference.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cat.xlagunas.conference.video.CallVideo

/** A video that draws nothing; tests only tell one from another. */
class FakeCallVideo : CallVideo {
    @Composable
    override fun Render(
        mediaOverlay: Boolean,
        modifier: Modifier,
    ) = Unit
}
