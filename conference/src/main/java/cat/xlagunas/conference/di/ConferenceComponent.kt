package cat.xlagunas.conference.di

import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.ConferenceActivity
import cat.xlagunas.core.di.Feature
import cat.xlagunas.viv.dagger.ApplicationComponent
import dagger.BindsInstance
import dagger.Component

@Component(modules = [ConferenceModule::class, ConferenceBindingsModule::class], dependencies = [ApplicationComponent::class])
@Feature
interface ConferenceComponent {
    @Component.Builder
    interface Builder {
        fun parent(component: ApplicationComponent): Builder

        @BindsInstance
        fun target(target: CallTarget): Builder

        fun build(): ConferenceComponent

        @BindsInstance
        fun activity(activity: ConferenceActivity): Builder
    }

    fun inject(activity: ConferenceActivity)
}
