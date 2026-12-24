package cat.xlagunas.viv.di

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.push.FirebasePushTokenSource
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LegacyPreferencesCompatibilityTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val rawPreferences: SharedPreferences =
        context.getSharedPreferences("preferences", Context.MODE_PRIVATE)
    private val now = 1_700_000_000_000L
    private val timeProvider =
        object : TimeProvider {
            override fun getTimeMillis() = now
        }

    private fun writeLegacyFile() {
        rawPreferences.edit()
            .putString("token_preferences", "legacy-token")
            .putLong("current_user_preference", 42L)
            .putBoolean("pushTokenRegistered", true)
            .putLong("LAST_MODIFIED_DATE", now - 1000)
            .commit()
    }

    @Test
    fun givenLegacyPreferencesFile_whenStoresRead_thenValuesAreKept() =
        runTest {
            writeLegacyFile()
            val settings = ApplicationModule().provideKeyValueStore(context)

            val auth = AuthPreferenceDataStore(settings)
            val push = PushTokenProviderImpl(settings, FirebasePushTokenSource())
            val cache = ContactCacheImpl(settings, timeProvider)

            assertThat(auth.authToken()).isEqualTo("legacy-token")
            assertThat(auth.isAuthTokenAvailable()).isTrue()
            assertThat(auth.getCurrentUserId()).isEqualTo(42L)
            assertThat(push.isTokenRegistered()).isTrue()
            assertThat(cache.isCacheValid()).isTrue()
        }

    @Test
    fun givenStoresWrite_whenReadRaw_thenTypesMatchLegacy() =
        runTest {
            val settings = ApplicationModule().provideKeyValueStore(context)
            val auth = AuthPreferenceDataStore(settings)
            val push = PushTokenProviderImpl(settings, FirebasePushTokenSource())
            val cache = ContactCacheImpl(settings, timeProvider)

            auth.insertAuthToken("t")
            auth.updateCurrentUserId(7L)
            push.markTokenAsRegistered()
            cache.updateCache()

            assertThat(rawPreferences.getString("token_preferences", null)).isEqualTo("t")
            assertThat(rawPreferences.getLong("current_user_preference", -1)).isEqualTo(7L)
            assertThat(rawPreferences.getBoolean("pushTokenRegistered", false)).isTrue()
            assertThat(rawPreferences.getLong("LAST_MODIFIED_DATE", 0)).isEqualTo(now)
        }

    @Test
    fun givenLegacyValues_whenSettingsCleared_thenAllKeysAreGone() {
        writeLegacyFile()

        ApplicationModule().provideKeyValueStore(context).clear()

        assertThat(rawPreferences.all.keys).isEmpty()
    }
}
