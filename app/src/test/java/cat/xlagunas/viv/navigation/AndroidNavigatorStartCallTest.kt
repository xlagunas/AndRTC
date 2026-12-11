package cat.xlagunas.viv.navigation

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.viv.AndroidNavigator
import cat.xlagunas.viv.TopActivityProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AndroidNavigatorStartCallTest {
    private val activity =
        Robolectric.buildActivity(AppCompatActivity::class.java).create().get()
    private val provider = TopActivityProvider().apply { onActivityResumed(activity) }
    private val navigator = AndroidNavigator(provider)

    @Test
    fun givenAContact_whenStartCall_thenOpensTheInAppEntryOnceWithTheContact() {
        navigator.startCall(10, "Jordi", "jordi")

        val started = shadowOf(activity).nextStartedActivity
        assertThat(started.component?.className).isEqualTo(ConferenceEntry.IN_APP_ENTRY_CLASS)
        assertThat(started.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP).isEqualTo(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertThat(started.getLongExtra(ConferenceEntry.EXTRA_CONTACT_ID, -1)).isEqualTo(10L)
        assertThat(started.getStringExtra(ConferenceEntry.EXTRA_CONTACT_NAME)).isEqualTo("Jordi")
        assertThat(started.getStringExtra(ConferenceEntry.EXTRA_CONTACT_USERNAME)).isEqualTo("jordi")
    }

    @Test
    fun givenTheConferenceFeatureIsNotInstalled_whenStartCall_thenDoesNotCrash() {
        val withoutConference =
            Robolectric.buildActivity(ActivityWithoutConference::class.java).create().get()
        val navigator = AndroidNavigator(TopActivityProvider().apply { onActivityResumed(withoutConference) })

        navigator.startCall(10, "Jordi", "jordi")

        assertThat(withoutConference.startAttempts).isEqualTo(1)
    }

    /** Starts nothing, as a device without the conference split: the activity is not found. */
    class ActivityWithoutConference : AppCompatActivity() {
        var startAttempts = 0

        override fun startActivity(intent: Intent) {
            startAttempts++
            throw ActivityNotFoundException("No activity for $intent")
        }
    }
}
