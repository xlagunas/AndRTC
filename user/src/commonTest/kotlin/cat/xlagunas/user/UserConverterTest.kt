package cat.xlagunas.user

import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.core.persistence.db.UserEntity
import kotlin.test.Test

class UserConverterTest {
    private val converter = UserConverter()

    @Test
    fun givenEntityWithoutPicture_whenToUser_thenImageUrlIsEmpty() {
        val user = converter.toUser(UserEntity(3, "anna", "Anna", "Puig", "anna@example.com", null))

        assertThat(user.imageUrl).isEqualTo("")
    }
}
