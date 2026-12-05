package cat.xlagunas.conference.data

import cat.xlagunas.signaling.domain.Session

/** The WebRTC video sinks the conference screen renders into. */
interface ConferenceRenderers {
    fun getLocalRenderer(): ProxyVideoSink

    /** The sink [user]'s remote video is delivered to. */
    fun getRemoteRenderer(user: Session): ProxyVideoSink
}
