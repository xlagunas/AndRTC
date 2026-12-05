package cat.xlagunas.conference.data

import co.touchlab.kermit.Logger
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

private val log = Logger.withTag("VivSdpObserver")

abstract class VivSdpObserver(
    private val contactId: String,
) : SdpObserver {
    override fun onSetFailure(p0: String) {
        log.e("setOnFailure for peer $contactId created: $p0")
    }

    override fun onSetSuccess() {
        log.i("onSetSuccess called for peer $contactId")
    }

    override fun onCreateSuccess(sessionDescription: SessionDescription) {
        log.i("onCreateSuccess called for peer $contactId")
    }

    override fun onCreateFailure(p0: String) {
        log.e("onCreateFailure for peer $contactId created: $p0")
    }
}
