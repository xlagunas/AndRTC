package cat.xlagunas.signaling.data

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import co.touchlab.kermit.Logger
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter

private val log = Logger.withTag("LifecycleAwareSocketIOProvider")

fun createSocket(
    webSocketUrl: String,
    options: IO.Options,
): Socket = IO.socket(webSocketUrl, options)

class LifecycleAwareSocketIOProvider(
    activity: AppCompatActivity,
    webSocketUrl: String,
    options: IO.Options,
) : DefaultLifecycleObserver, SocketIOEmitterProvider {
    private val socket = createSocket(webSocketUrl, options)

    init {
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
