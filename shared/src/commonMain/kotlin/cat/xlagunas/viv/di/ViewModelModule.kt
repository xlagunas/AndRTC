package cat.xlagunas.viv.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.di.ViewModelFactory
import cat.xlagunas.core.di.ViewModelKey
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.notifications.NotificationsViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.viv.home.MainViewModel
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoMap

@BindingContainer
abstract class ViewModelModule {
    @Binds
    @IntoMap
    @ViewModelKey(RegisterViewModel::class)
    abstract fun provideRegisterViewModel(registerViewModel: RegisterViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(LoginViewModel::class)
    abstract fun provideLoginViewModel(loginViewModel: LoginViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(MainViewModel::class)
    abstract fun provideContactViewModel(mainViewModel: MainViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(ContactViewModel::class)
    abstract fun provideContactsViewModel(contactViewModel: ContactViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(AddContactViewModel::class)
    abstract fun provideAddContactViewModel(viewModel: AddContactViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(ProfileViewModel::class)
    abstract fun provideProfileViewModel(profileViewModel: ProfileViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(SocialLoginViewModel::class)
    abstract fun provideSocialLoginViewModel(viewModel: SocialLoginViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(SocialRegisterViewModel::class)
    abstract fun provideSocialRegisterViewModel(viewModel: SocialRegisterViewModel): ViewModel

    @Binds
    @IntoMap
    @ViewModelKey(NotificationsViewModel::class)
    abstract fun provideNotificationsViewModel(notificationsViewModel: NotificationsViewModel): ViewModel

    @Binds
    abstract fun bindViewModelFactory(factory: ViewModelFactory): ViewModelProvider.Factory
}
