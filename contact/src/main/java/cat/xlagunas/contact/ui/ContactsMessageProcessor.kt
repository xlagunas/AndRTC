package cat.xlagunas.contact.ui

import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.push.MessageProcessor
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val log = Logger.withTag("ContactsMessageProcessor")

@Inject
class ContactsMessageProcessor(
    private val contactRepository: ContactRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : MessageProcessor {
    override fun processMessage(message: cat.xlagunas.core.push.Message) {
        scope.launch {
            try {
                contactRepository.forceUpdate()
                log.d("Push notification received, updating roster")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.e("Error updating roster after push", e)
            }
        }
    }
}
