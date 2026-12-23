package cat.xlagunas.designsystem.brand

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivBrandColors
import kotlin.test.Test

class VivMarkTest {
    private fun ImageVector.paths(): List<VectorPath> = root.filterIsInstance<VectorPath>()

    @Test
    fun givenAnyColour_whenBuildingMark_thenRecDotStaysRed() {
        listOf(Color.White, Color.Black).forEach { color ->
            val recDot = vivMarkVector(color).paths()[2]
            assertThat(recDot.fill).isEqualTo(SolidColor(VivBrandColors.Rec))
        }
    }

    @Test
    fun givenColour_whenBuildingMark_thenBracketsAndVUseIt() {
        val color = Color(0xFF123456)
        val paths = vivMarkVector(color).paths()
        assertThat(paths[0].stroke).isEqualTo(SolidColor(color))
        assertThat(paths[1].stroke).isEqualTo(SolidColor(color))
    }

    @Test
    fun givenMark_thenItIs40By40() {
        val mark = vivMarkVector(Color.Black)
        assertThat(mark.defaultWidth).isEqualTo(40.dp)
        assertThat(mark.defaultHeight).isEqualTo(40.dp)
        assertThat(mark.viewportWidth).isEqualTo(40f)
        assertThat(mark.viewportHeight).isEqualTo(40f)
    }
}
