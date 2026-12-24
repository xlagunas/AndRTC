package cat.xlagunas.conference.video

import cat.xlagunas.signaling.domain.Session

/** The videos the conference screen shows. */
interface ConferenceRenderers {
    fun localVideo(): CallVideo

    /** [user]'s remote video. */
    fun remoteVideo(user: Session): CallVideo
}
