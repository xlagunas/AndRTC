package cat.xlagunas.contact.data

import cat.xlagunas.contact.domain.TimeProvider
import kotlin.time.Clock

class SystemTimeProvider : TimeProvider {
    override fun getTimeMillis(): Long {
        return Clock.System.now().toEpochMilliseconds()
    }
}
