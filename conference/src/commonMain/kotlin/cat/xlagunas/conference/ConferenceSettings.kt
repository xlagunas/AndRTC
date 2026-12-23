package cat.xlagunas.conference

/** Values that depend on the environment (development, production, e2e); the app provides them. */
data class ConferenceSettings(val websocketUrl: String)
