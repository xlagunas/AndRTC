package cat.xlagunas.user.register

data class RegisterForm(
    val username: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val password: String,
)

enum class ErrorKey { Required, InvalidEmail }

data class RegisterFormErrors(
    val username: ErrorKey? = null,
    val firstName: ErrorKey? = null,
    val lastName: ErrorKey? = null,
    val email: ErrorKey? = null,
    val password: ErrorKey? = null,
) {
    val hasErrors: Boolean
        get() = listOf(username, firstName, lastName, email, password).any { it != null }
}

/** Platform-free validation of the register form; the screen maps [ErrorKey]s to strings. */
object RegisterFormValidator {
    private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun validate(form: RegisterForm) =
        RegisterFormErrors(
            username = required(form.username),
            firstName = required(form.firstName),
            lastName = required(form.lastName),
            email =
                when {
                    form.email.isBlank() -> ErrorKey.Required
                    !emailPattern.matches(form.email.trim()) -> ErrorKey.InvalidEmail
                    else -> null
                },
            password = if (form.password.isEmpty()) ErrorKey.Required else null,
        )

    private fun required(value: String) = if (value.isBlank()) ErrorKey.Required else null
}
