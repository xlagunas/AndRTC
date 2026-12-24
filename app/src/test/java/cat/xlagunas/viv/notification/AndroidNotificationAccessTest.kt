package cat.xlagunas.viv.notification

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class AndroidNotificationAccessTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val access = AndroidNotificationAccess(app, NotificationManagerCompat.from(app), CHANNEL)

    @Test
    fun givenAndroid13WithoutPermission_whenAsked_thenNeedsPermission() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertThat(access.needsPermission()).isTrue()
    }

    @Test
    fun givenAndroid13WithPermission_whenAsked_thenDoesNotNeedIt() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertThat(access.needsPermission()).isFalse()
    }

    @Test
    @Config(sdk = [32])
    fun givenAndroid12_whenAsked_thenDoesNotNeedPermission() {
        assertThat(access.needsPermission()).isFalse()
    }

    @Test
    fun givenAppAndChannelOn_whenAsked_thenEnabled() {
        givenAppNotifications(enabled = true)
        givenCallsChannel(NotificationManager.IMPORTANCE_HIGH)

        assertThat(access.areEnabled()).isTrue()
    }

    @Test
    fun givenChannelNotCreatedYet_whenAsked_thenEnabled() {
        givenAppNotifications(enabled = true)

        assertThat(access.areEnabled()).isTrue()
    }

    @Test
    fun givenAppNotificationsOff_whenAsked_thenNotEnabled() {
        givenAppNotifications(enabled = false)
        givenCallsChannel(NotificationManager.IMPORTANCE_HIGH)

        assertThat(access.areEnabled()).isFalse()
    }

    @Test
    fun givenOnlyCallsChannelOff_whenAsked_thenNotEnabled() {
        givenAppNotifications(enabled = true)
        givenCallsChannel(NotificationManager.IMPORTANCE_NONE)

        assertThat(access.areEnabled()).isFalse()
    }

    private fun givenAppNotifications(enabled: Boolean) = shadowOf(manager).setNotificationsEnabled(enabled)

    private fun givenCallsChannel(importance: Int) = manager.createNotificationChannel(NotificationChannel(CHANNEL, "Calls", importance))

    private companion object {
        const val CHANNEL = "calls"
    }
}
