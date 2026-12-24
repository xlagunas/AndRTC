package cat.xlagunas.viv.push

import cat.xlagunas.call.AndroidIncomingCallNotifier
import cat.xlagunas.call.CallMessageProcessor
import cat.xlagunas.call.IncomingCallNotifier
import cat.xlagunas.contact.ui.ContactsMessageProcessor
import cat.xlagunas.core.push.MessageProcessor
import cat.xlagunas.core.push.MessageType
import cat.xlagunas.push.PushMessageProcessorKey
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoMap

@BindingContainer
abstract class PushMessageProcessorsModule {
    // TODO DIFFERENT KEYS RETURN SAME INSTANCE SO FAR UNTIL DIFFERENT ACTIONS ARE IMPLEMENTED
    @Binds
    @IntoMap
    @PushMessageProcessorKey(MessageType.REQUEST_FRIENDSHIP)
    abstract fun provideContactsMessageProcessor(contactsMessageProcessor: ContactsMessageProcessor): MessageProcessor

    @Binds
    @IntoMap
    @PushMessageProcessorKey(MessageType.ACCEPT_FRIENDSHIP)
    abstract fun provideAcceptedContactsMessageProcessor(contactsMessageProcessor: ContactsMessageProcessor): MessageProcessor

    @Binds
    @IntoMap
    @PushMessageProcessorKey(MessageType.REJECT_FRIENDSHIP)
    abstract fun provideRejectContactsMessageProcessor(contactsMessageProcessor: ContactsMessageProcessor): MessageProcessor

    @Binds
    @IntoMap
    @PushMessageProcessorKey(MessageType.CREATE_CALL)
    abstract fun provideCallsMessageProcessor(callMessageProcessor: CallMessageProcessor): MessageProcessor

    @Binds
    abstract fun provideIncomingCallNotifier(notifier: AndroidIncomingCallNotifier): IncomingCallNotifier
}
