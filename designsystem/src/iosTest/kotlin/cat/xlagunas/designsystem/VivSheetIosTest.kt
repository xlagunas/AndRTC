package cat.xlagunas.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.platform.VivSheet
import cat.xlagunas.designsystem.platform.useScreenPositionsForDragVelocity
import cat.xlagunas.designsystem.theme.VivTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class VivSheetIosTest {
    @Test
    fun givenOpenSheet_whenDraggedDownByAFingerThatSlowsDown_thenDismissed() =
        runComposeUiTest {
            useScreenPositionsForDragVelocity()
            var dismissals = 0
            setContent {
                VivTheme {
                    VivSheet(onDismissRequest = { dismissals++ }, title = "Add contact") {
                        Box(Modifier.height(400.dp))
                    }
                }
            }
            waitForIdle()
            val start = onNodeWithText("Add contact").fetchSemanticsNode().boundsInRoot.center

            // The root does not move with the sheet, so these are the positions of the finger on the screen.
            onAllNodes(isRoot()).onLast().performTouchInput {
                down(start)
                val steps = 30
                for (step in 1..steps) {
                    val travelled = 360.dp.toPx() * sin(PI / 2 * step / steps).toFloat()
                    moveTo(start + Offset(0f, travelled), delayMillis = 16)
                }
                up()
            }
            waitForIdle()

            assertThat(dismissals).isEqualTo(1)
        }
}
