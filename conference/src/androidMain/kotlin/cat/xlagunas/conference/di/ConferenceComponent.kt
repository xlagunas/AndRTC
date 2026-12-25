package cat.xlagunas.conference.di

import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.ConferenceActivity
import cat.xlagunas.core.di.Feature
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Provides

@DependencyGraph(bindingContainers = [ConferenceCommonModule::class, ConferenceModule::class, ConferenceBindingsModule::class])
@Feature
interface ConferenceComponent {
    fun inject(activity: ConferenceActivity)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes dependencies: ConferenceDependencies,
            @Provides target: CallTarget,
        ): ConferenceComponent
    }
}
