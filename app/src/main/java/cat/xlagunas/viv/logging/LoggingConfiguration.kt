package cat.xlagunas.viv.logging

import co.touchlab.kermit.Logger
import co.touchlab.kermit.platformLogWriter

/**
 * Configures Kermit: the platform writer (Logcat) in debug builds, no writer otherwise.
 * A production writer (e.g. Crashlytics) is added here later.
 */
fun configureLogging(debug: Boolean) {
    if (debug) {
        Logger.setLogWriters(platformLogWriter())
    } else {
        Logger.setLogWriters(emptyList())
    }
}
