package cat.xlagunas.viv.call

import cat.xlagunas.conference.OpenCall
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import co.touchlab.kermit.Logger
import platform.UIKit.UIViewController

private val log = Logger.withTag("IosCallLauncher")

/**
 * Shows a call over the whole app, outside its navigation, and one at a time: the one on screen always wins.
 * Main thread only.
 */
class IosCallLauncher(
    private val presenter: () -> UIViewController,
    private val createCall: (target: CallTarget, onClosed: () -> Unit) -> OpenCall,
    /** Whether the phone must not lock itself. */
    private val keepAwake: (Boolean) -> Unit,
    private val animated: Boolean = true,
) : CallLauncher {
    private var current: OpenCall? = null

    override fun start(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    ) = open(CallTarget.Outgoing(CallContact(contactId, contactName, contactUsername, contactImageUrl)))

    /** Joins a call that somebody else created. */
    fun join(roomId: String) = open(CallTarget.Incoming(roomId))

    private fun open(target: CallTarget) {
        if (current != null) {
            log.w("Ignoring a call: there is one on screen")
            return
        }
        // Forgotten once closed: the call holds this lambda, through its screen, and Kotlin cannot free that cycle.
        var open: OpenCall? = null
        val call =
            createCall(target) {
                open?.let {
                    open = null
                    close(it)
                }
            }
        open = call
        current = call
        keepAwake(true)
        presenter().presentViewController(call.controller, animated, null)
    }

    private fun close(call: OpenCall) {
        call.close()
        keepAwake(false)
        // Until it has left, UIKit would not show another one.
        call.controller.dismissViewControllerAnimated(animated) { current = null }
    }
}
