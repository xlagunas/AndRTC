package cat.xlagunas.contact.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import cat.xlagunas.contact.R

/**
 * Shows [failedMessage] in an indefinite snackbar with "Try again" and a dismiss action each time
 * [actionState] becomes a failure, then reports whether the user chose to retry.
 */
@Composable
internal fun <A> ActionFailedSnackbar(
    hostState: SnackbarHostState,
    failedMessage: String?,
    actionState: ActionState<A>,
    onErrorHandled: (retry: Boolean) -> Unit,
) {
    val retryLabel = stringResource(R.string.contacts_retry)
    val currentOnErrorHandled by rememberUpdatedState(onErrorHandled)
    LaunchedEffect(actionState) {
        if (actionState is ActionState.Failed && failedMessage != null) {
            val result =
                hostState.showSnackbar(
                    message = failedMessage,
                    actionLabel = retryLabel,
                    withDismissAction = true,
                    duration = SnackbarDuration.Indefinite,
                )
            currentOnErrorHandled(result == SnackbarResult.ActionPerformed)
        }
    }
}
