package cat.xlagunas.contact.core

import assertk.Assert
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.core.persistence.db.FriendEntity

/**
 * Runs [act], which performs a failing contact action and waits for it to finish, then asserts
 * the stored contacts of [userId] are still [seeded], nothing navigated and the ViewModel
 * returned by [act] reports the failure of [failedAction] through [actionStateOf].
 */
fun <VM> ContactCoreHarness.assertStoredContactsUnchangedAndFailed(
    seeded: List<FriendEntity>,
    failedAction: Any,
    actionStateOf: (VM) -> ActionState<*>,
    userId: Long = 3,
    act: () -> VM,
) {
    val viewModel = act()

    assertThat(storedFriends(userId)).isEqualTo(seeded)
    assertThat(navigator.calls.values).isEmpty()
    assertThat(actionStateOf(viewModel)).isFailedWith(failedAction)
}

/** Asserts the state is a failure of [action], whatever its failure id. */
fun Assert<ActionState<*>>.isFailedWith(action: Any?) =
    isInstanceOf(ActionState.Failed::class).transform("action") { it.action }.isEqualTo(action)
