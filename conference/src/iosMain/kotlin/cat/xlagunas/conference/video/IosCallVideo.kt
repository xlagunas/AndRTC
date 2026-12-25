package cat.xlagunas.conference.video

import platform.UIKit.UIView

/** A [CallVideo] of iOS, implemented in Swift over WebRTC. Call it from the main thread. */
interface IosCallVideo : CallVideo {
    /** A new view that shows the video until [releaseView]. */
    fun makeView(): UIView

    /** Stops showing the video on [view], one that [makeView] made. */
    fun releaseView(view: UIView)
}
