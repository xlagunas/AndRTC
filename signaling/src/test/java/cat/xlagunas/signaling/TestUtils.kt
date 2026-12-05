package cat.xlagunas.signaling

import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.signaling.domain.Session

object TestUtils {
    fun fakeLocalSession(): Session = UserSession("1234")

    fun fakeOfferSessionDescription() =
        Sdp(
            SdpType.OFFER,
            "fake offer description",
        )

    fun fakeAnswerSessionDescription() =
        Sdp(
            SdpType.ANSWER,
            "fake answer description",
        )

    fun fakeIceCandidate() =
        IceCandidate(
            "fakeSdpMid",
            1024,
            "fakeSdp for ice candidate string",
        )

    fun fakeIceCandidateMessage() =
        IceCandidateMessage(
            fakeLocalSession(),
            fakeIceCandidate(),
        )

    fun fakeAnswerSessionMessage() =
        AnswerMessage(
            fakeLocalSession(),
            fakeAnswerSessionDescription(),
        )

    fun fakeOfferSessionMessage() =
        OfferMessage(
            fakeLocalSession(),
            fakeOfferSessionDescription(),
        )
}
