package cat.xlagunas.contact.ui

/** The state of a user action that can fail and be retried, such as a network request. */
sealed interface ActionState<out A> {
    data object Idle : ActionState<Nothing>

    data class InProgress<A>(val action: A) : ActionState<A>

    /**
     * [action] failed. [id] tells failures apart: a retry that fails again is a new failure even when
     * the screen never saw the states in between, so its error is shown again.
     */
    data class Failed<A>(val action: A, val id: Long) : ActionState<A>
}
