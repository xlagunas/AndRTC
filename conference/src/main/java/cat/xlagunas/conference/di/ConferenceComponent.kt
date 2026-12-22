package cat.xlagunas.conference.di

import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.ConferenceActivity
import cat.xlagunas.core.di.Feature
import cat.xlagunas.viv.dagger.ApplicationComponent
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Provides

@DependencyGraph(bindingContainers = [ConferenceModule::class, ConferenceBindingsModule::class])
@Feature
interface ConferenceComponent {
    fun inject(activity: ConferenceActivity)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes parent: ApplicationComponent,
            @Provides target: CallTarget,
            @Provides activity: ConferenceActivity,
        ): ConferenceComponent
    }
}
