package cat.xlagunas.viv.navigation

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import cat.xlagunas.conference.ui.ConferenceActivity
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
        navigator.startCall(10, "Jordi", "jordi", "https://example.com/jordi.png")

        val started = shadowOf(activity).nextStartedActivity
        assertThat(started.component?.className).isEqualTo(ConferenceEntry.IN_APP_ENTRY_CLASS)
        assertThat(started.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP).isEqualTo(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertThat(started.getLongExtra(ConferenceEntry.EXTRA_CONTACT_ID, -1)).isEqualTo(10L)
        assertThat(started.getStringExtra(ConferenceEntry.EXTRA_CONTACT_NAME)).isEqualTo("Jordi")
        assertThat(started.getStringExtra(ConferenceEntry.EXTRA_CONTACT_USERNAME)).isEqualTo("jordi")
        assertThat(started.getStringExtra(ConferenceEntry.EXTRA_CONTACT_IMAGE))
            .isEqualTo("https://example.com/jordi.png")
    }

    @Test
    fun givenTheInstalledApp_whenTheInAppEntryIsLookedUp_thenItIsPrivateAndOpensTheConference() {
        val entry = activity.packageManager.getActivityInfo(ComponentName(activity, ConferenceEntry.IN_APP_ENTRY_CLASS), 0)

        assertThat(entry.targetActivity).isEqualTo(ConferenceActivity::class.java.name)
        assertThat(entry.exported).isFalse()
    }
}
