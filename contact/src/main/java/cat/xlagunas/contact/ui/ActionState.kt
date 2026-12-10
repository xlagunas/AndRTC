package cat.xlagunas.contact.ui

/** The state of a user action that can fail and be retried, such as a network request. */
sealed interface ActionState<out A> {
    data object Idle : ActionState<Nothing>

    data class InProgress<A>(val action: A) : ActionState<A>

    data class Failed<A>(val action: A) : ActionState<A>
}
