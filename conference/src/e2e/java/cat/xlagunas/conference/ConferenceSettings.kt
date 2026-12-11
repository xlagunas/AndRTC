package cat.xlagunas.conference

// The e2e variant has no signaling server: it points at e2e-backend, so calls stay ringing.
object ConferenceSettings {
    const val WEBSOCKET_URL = "http://10.0.2.2:8484"
}
