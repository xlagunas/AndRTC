package cat.xlagunas.user.register

import cat.xlagunas.user.User

class RegisterUserConverter {
    fun toUser(form: RegisterForm) =
        User(
            form.username,
            form.firstName,
            form.lastName,
            form.email.trim(),
            "",
            form.password,
        )
}
