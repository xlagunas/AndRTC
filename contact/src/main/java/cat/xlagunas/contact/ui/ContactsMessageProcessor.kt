package cat.xlagunas.contact.ui

import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.push.MessageProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

class ContactsMessageProcessor
    @Inject
    constructor(
        private val contactRepository: ContactRepository,
        @ApplicationScope private val scope: CoroutineScope,
    ) : MessageProcessor {
        override fun processMessage(message: cat.xlagunas.core.push.Message) {
            scope.launch {
                try {
                    contactRepository.forceUpdate()
                    Timber.d("Push notification received, updating roster")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.e(e, "Error updating roster after push")
                }
            }
        }
    }
