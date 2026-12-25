package cat.xlagunas.core.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import kotlin.test.Test

class ViewModelFactoryTest {
    private class FooViewModel : ViewModel()

    @Test
    fun givenRegisteredViewModel_whenCreatedByClass_thenReturnsIt() {
        val factory = ViewModelFactory(mapOf(FooViewModel::class to { FooViewModel() }))

        assertThat(factory.create(FooViewModel::class, CreationExtras.Empty)).isInstanceOf<FooViewModel>()
    }

    @Test
    fun givenUnknownViewModel_whenCreated_thenFailsNamingIt() {
        val failure = assertFailure { ViewModelFactory(emptyMap()).create(FooViewModel::class, CreationExtras.Empty) }

        failure.isInstanceOf<IllegalArgumentException>()
        failure.messageContains("FooViewModel")
    }
}
