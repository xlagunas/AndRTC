package cat.xlagunas.user.register

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class RegisterFormValidatorTest {
    private val validForm =
        RegisterForm(
            username = "ada",
            firstName = "Ada",
            lastName = "Lovelace",
            email = "ada@example.com",
            password = "secret",
        )

    @Test
    fun givenEmptyForm_whenValidate_thenAllFieldsRequired() {
        val errors = RegisterFormValidator.validate(RegisterForm("", "", "", "", ""))

        assertThat(errors.username).isEqualTo(ErrorKey.Required)
        assertThat(errors.firstName).isEqualTo(ErrorKey.Required)
        assertThat(errors.lastName).isEqualTo(ErrorKey.Required)
        assertThat(errors.email).isEqualTo(ErrorKey.Required)
        assertThat(errors.password).isEqualTo(ErrorKey.Required)
    }

    @Test
    fun givenInvalidEmail_whenValidate_thenInvalidEmail() {
        val errors = RegisterFormValidator.validate(validForm.copy(email = "not-an-email"))

        assertThat(errors.email).isEqualTo(ErrorKey.InvalidEmail)
        assertThat(errors.username).isNull()
    }

    @Test
    fun givenValidForm_whenValidate_thenNoErrors() {
        val errors = RegisterFormValidator.validate(validForm)

        assertThat(errors).isEqualTo(RegisterFormErrors())
        assertThat(errors.hasErrors).isEqualTo(false)
    }
}
