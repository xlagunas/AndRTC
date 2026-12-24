package cat.xlagunas.designsystem.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Shows short messages on the [hostState] of the root, in the root's [scope]: a message outlives the
 * screen that asked for it. Messages queue behind the one on screen.
 */
class VivMessages(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    fun show(
        actionLabel: (suspend () -> String)? = null,
        onAction: () -> Unit = {},
        text: suspend () -> String,
    ) {
        scope.launch {
            val result = hostState.showSnackbar(text(), actionLabel?.invoke(), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}
