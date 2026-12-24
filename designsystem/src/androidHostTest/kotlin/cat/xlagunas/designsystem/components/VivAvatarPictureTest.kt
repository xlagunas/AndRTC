package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.designsystem.theme.VivTheme
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.test.FakeImageLoaderEngine
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import kotlin.test.AfterTest
import kotlin.test.Test

private const val PICTURE = "https://lh3.googleusercontent.com/a/x"

@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VivAvatarPictureTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val requested = mutableListOf<Any>()

    @AfterTest
    fun tearDown() = SingletonImageLoader.reset()

    @Test
    fun givenHttpsUrl_whenPictureUrl_thenKept() {
        assertThat(pictureUrl(PICTURE)).isEqualTo(PICTURE)
    }

    @Test
    fun givenAnythingElse_whenPictureUrl_thenNull() {
        listOf(null, "", " ", "http://a/b", "STRING_REFERENCE_FOR_DEFAULT_IMAGE_IN_USER_CONVERTER").forEach {
            assertThat(pictureUrl(it), name = "pictureUrl($it)").isNull()
        }
    }

    @Test
    fun givenPicture_whenLoaded_thenDrawnOverTheInitials() {
        loadPicturesWith { ColorImage(color = RED, width = 100, height = 100) }

        composeRule.setContent {
            VivTheme { Box(Modifier.testTag("avatar")) { VivAvatar("Ada Lovelace", "ada", imageUrl = PICTURE) } }
        }

        val image = composeRule.onNodeWithTag("avatar").captureToImage()
        assertThat(image.toPixelMap()[image.width / 2, image.height / 2]).isEqualTo(Color.Red)
        assertThat(requested).containsExactly(PICTURE)
    }

    @Test
    fun givenPicture_whenDownloadFails_thenInitialsStay() {
        loadPicturesWith(image = null)

        composeRule.setContent {
            VivTheme {
                Row {
                    Box(Modifier.testTag("plain")) { VivAvatar("Ada Lovelace", "ada") }
                    Box(Modifier.testTag("failed")) { VivAvatar("Ada Lovelace", "ada", imageUrl = PICTURE) }
                }
            }
        }

        val plain = composeRule.onNodeWithTag("plain").captureToImage()
        val failed = composeRule.onNodeWithTag("failed").captureToImage()
        assertThat(failed.pixels()).isEqualTo(plain.pixels())
        assertThat(requested).containsExactly(PICTURE)
    }

    @Test
    fun givenPlainHttpUrl_whenDrawn_thenNothingIsDownloaded() {
        loadPicturesWith { ColorImage(color = RED, width = 100, height = 100) }

        composeRule.setContent { VivTheme { VivAvatar("Ada Lovelace", "ada", imageUrl = "http://a/b") } }
        composeRule.waitForIdle()

        assertThat(requested).isEmpty()
    }

    /** Answers every picture request with [image], or with an error when there is none. */
    private fun loadPicturesWith(image: (() -> ColorImage)?) {
        val engine =
            FakeImageLoaderEngine
                .Builder()
                .default(
                    Interceptor { chain ->
                        requested += chain.request.data
                        if (image == null) {
                            ErrorResult(null, chain.request, RuntimeException("no connection"))
                        } else {
                            coil3.request.SuccessResult(image(), chain.request)
                        }
                    },
                ).build()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(RuntimeEnvironment.getApplication()).components { add(engine) }.build(),
        )
    }

    private fun ImageBitmap.pixels(): List<Color> {
        val map = toPixelMap()
        return (0 until height).flatMap { y -> (0 until width).map { x -> map[x, y] } }
    }

    private companion object {
        const val RED = 0xFFFF0000.toInt()
    }
}
