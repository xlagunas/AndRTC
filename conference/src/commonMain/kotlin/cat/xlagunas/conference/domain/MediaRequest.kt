package cat.xlagunas.conference.domain

/** The media a user wants to exchange in a conference, independent of any WebRTC type. */
data class MediaRequest(val audio: Boolean, val video: Boolean)
