package cat.xlagunas.test.utils

import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import coil3.test.FakeImageLoaderEngine

/** Stands in for Coil's image loader: it downloads nothing and remembers the pictures asked for. */
@OptIn(DelicateCoilApi::class)
class RecordingPictureLoader(context: PlatformContext) : AutoCloseable {
    private val urls = mutableListOf<Any>()

    val requested: List<Any> get() = urls

    init {
        val engine =
            FakeImageLoaderEngine
                .Builder()
                .default(
                    Interceptor { chain ->
                        urls += chain.request.data
                        SuccessResult(ColorImage(), chain.request)
                    },
                ).build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(engine) }.build())
    }

    override fun close() = SingletonImageLoader.reset()
}
