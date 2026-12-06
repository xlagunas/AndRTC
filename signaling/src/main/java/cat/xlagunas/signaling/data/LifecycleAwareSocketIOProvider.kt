package cat.xlagunas.signaling.data

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import co.touchlab.kermit.Logger
import io.socket.client.IO
import io.socket.emitter.Emitter
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import javax.inject.Inject

private val log = Logger.withTag("LifecycleAwareSocketIOProvider")

/**
 * Keeps the app [OkHttpClient] on purpose: the Socket.IO Java client (and the WebRTC stack) can only
 * use OkHttp, through `IO.setDefaultOkHttpWebSocketFactory` / `IO.setDefaultOkHttpCallFactory`.
 * It is Android-only and is not replaced by Ktor.
 */
class LifecycleAwareSocketIOProvider
    @Inject
    constructor(
        activity: AppCompatActivity,
        okHttpClient: OkHttpClient,
        webSocketUrl: HttpUrl,
    ) : DefaultLifecycleObserver, SocketIOEmitterProvider {
        private val socket = IO.socket(webSocketUrl.toString())

        init {
            IO.setDefaultOkHttpWebSocketFactory(okHttpClient)
            IO.setDefaultOkHttpCallFactory(okHttpClient)
            activity.lifecycle.addObserver(this)
        }

        override fun getEmitter(): Emitter {
            return socket
        }

        override fun getId(): String {
            return socket.id()
        }

        override fun onResume(owner: LifecycleOwner) {
            if (!socket.connected()) {
                socket.connect()
                log.d("Connecting Socket.IO instance")
            }
        }

        override fun onPause(owner: LifecycleOwner) {
            socket.disconnect()
            log.d("Disconnecting Socket.IO instance")
        }
    }
