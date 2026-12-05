package cat.xlagunas.conference.ui

import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper

/**
 * Covers the media selector decision of [ConferenceActivity] (issue #202). The activity itself needs the
 * application's Dagger graph and the native WebRTC EGL context, and Robolectric cannot load the resources
 * of a dynamic feature module (it expects a base APK), so the Material bottom sheet cannot inflate here:
 * a host activity runs the same call with a plain [DialogFragment].
 */
@RunWith(RobolectricTestRunner::class)
class FirstCreationDialogTest {
    @Test
    fun givenFirstCreation_whenActivityStarts_thenShowsTheDialog() {
        val controller = Robolectric.buildActivity(HostActivity::class.java).setup()

        assertThat(dialogs(controller)).hasSize(1)
    }

    @Test
    fun givenDialogOpen_whenActivityIsRecreated_thenShowsOnlyTheRestoredDialog() {
        val controller = Robolectric.buildActivity(HostActivity::class.java).setup()

        controller.recreate()

        assertThat(dialogs(controller)).hasSize(1)
    }

    @Test
    fun givenDialogDismissed_whenActivityIsRecreated_thenDoesNotShowTheDialogAgain() {
        val controller = Robolectric.buildActivity(HostActivity::class.java).setup()
        // Picking a media dismisses the media selector.
        dialogs(controller).single().dismiss()
        ShadowLooper.idleMainLooper()

        controller.recreate()

        assertThat(dialogs(controller)).isEmpty()
    }

    private fun dialogs(controller: ActivityController<HostActivity>): List<TestDialog> {
        ShadowLooper.idleMainLooper()
        val fragmentManager = controller.get().supportFragmentManager
        fragmentManager.executePendingTransactions()
        return fragmentManager.fragments.filterIsInstance<TestDialog>()
    }

    class HostActivity : FragmentActivity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            showOnFirstCreation(supportFragmentManager, savedInstanceState, "Dialog", ::TestDialog)
        }
    }

    class TestDialog : DialogFragment()
}
