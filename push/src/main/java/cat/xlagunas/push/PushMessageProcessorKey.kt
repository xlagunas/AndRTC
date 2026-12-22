package cat.xlagunas.push

import cat.xlagunas.core.push.MessageType
import dev.zacsweers.metro.MapKey

@MustBeDocumented
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY_SETTER)
@Retention(AnnotationRetention.RUNTIME)
@MapKey
annotation class PushMessageProcessorKey(val value: MessageType)
