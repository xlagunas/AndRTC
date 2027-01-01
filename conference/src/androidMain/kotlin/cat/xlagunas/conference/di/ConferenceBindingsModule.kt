package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.PeerEngine
import cat.xlagunas.conference.data.WebRtcPeerEngine
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

/** The Android WebRTC. */
@BindingContainer
abstract class ConferenceBindingsModule {
    @Binds
    abstract fun bindPeerEngine(engine: WebRtcPeerEngine): PeerEngine
}
