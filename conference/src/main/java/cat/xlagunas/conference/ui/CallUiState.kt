package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase

/** The call screen: its [phase], who is called ([contact], null for an incoming call) and the local controls. */
data class CallUiState(
    val phase: CallPhase,
    val contact: CallContact?,
    val micOn: Boolean = true,
    val cameraOn: Boolean = true,
    val controlsVisible: Boolean = true,
)
