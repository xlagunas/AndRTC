package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.core.navigation.ConferenceEntry

/**
 * What the screen was opened for: a [roomId] (the incoming deep link) wins; otherwise an outgoing
 * call needs the contact's id, name and username ([contactImageUrl] is optional). Null when neither is
 * complete.
 */
internal fun callTargetFrom(
    roomId: String?,
    contactId: Long?,
    contactName: String?,
    contactUsername: String?,
    contactImageUrl: String? = null,
): CallTarget? =
    when {
        roomId != null -> CallTarget.Incoming(roomId)
        contactId != null && contactName != null && contactUsername != null ->
            CallTarget.Outgoing(CallContact(contactId, contactName, contactUsername, contactImageUrl))
        else -> null
    }

/** How the conference screen was opened. */
internal enum class ConferenceEntryKind {
    /** Through the non-exported in-app entry: the contact call button or the notification Answer action. */
    InApp,

    /** Through the exported activity: a room link from a browser or any other app. */
    External,
}

/**
 * The entry kind of an intent whose component is [componentClassName]. The in-app alias is not
 * exported, so no other app can start it: its component name cannot be forged.
 */
internal fun conferenceEntryKind(componentClassName: String?): ConferenceEntryKind =
    if (componentClassName == ConferenceEntry.IN_APP_ENTRY_CLASS) ConferenceEntryKind.InApp else ConferenceEntryKind.External

/** What the conference screen does with an intent. */
internal sealed interface ConferenceEntryDecision {
    val target: CallTarget

    /** Whether the user must confirm before the media starts or a room is joined. */
    val needsConfirmation: Boolean

    /** An in-app entry: the user's own tap started it, so the call starts at once. */
    data class Start(override val target: CallTarget) : ConferenceEntryDecision {
        override val needsConfirmation = false
    }

    /** An external room link: "Join call?" first. */
    data class ConfirmJoin(override val target: CallTarget.Incoming) : ConferenceEntryDecision {
        override val needsConfirmation = true
    }
}

/**
 * Decides what an intent of [kind] opens. An in-app entry starts its [callTargetFrom] target at once;
 * an external one only joins its [roomId], after a confirmation, and its contact extras are ignored
 * (another app must not place calls as the user). Null when there is nothing to open.
 */
internal fun conferenceEntryDecision(
    kind: ConferenceEntryKind,
    roomId: String?,
    contactId: Long?,
    contactName: String?,
    contactUsername: String?,
    contactImageUrl: String? = null,
): ConferenceEntryDecision? =
    when (kind) {
        ConferenceEntryKind.InApp ->
            callTargetFrom(roomId, contactId, contactName, contactUsername, contactImageUrl)?.let(ConferenceEntryDecision::Start)
        ConferenceEntryKind.External ->
            roomId?.let { ConferenceEntryDecision.ConfirmJoin(CallTarget.Incoming(it)) }
    }
