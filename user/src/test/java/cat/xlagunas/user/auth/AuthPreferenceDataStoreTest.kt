package cat.xlagunas.user.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.test.utils.CoreTestRule
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuthPreferenceDataStoreTest {
    @get:Rule
    val coreRule = CoreTestRule()

    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences =
            ApplicationProvider.getApplicationContext<Context>()
                .getSharedPreferences("auth-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun givenNoStoredUser_whenObservingCurrentUserId_thenEmitsMinusOne() =
        runTest {
            val dataStore = AuthPreferenceDataStore(preferences)

            dataStore.observeCurrentUserId().test {
                assertThat(awaitItem()).isEqualTo(-1L)
            }
        }

    @Test
    fun givenNoStoredUser_whenUpdatingUserIdTwice_thenEmitsMinusOneThenEachId() =
        runTest {
            val dataStore = AuthPreferenceDataStore(preferences)

            dataStore.observeCurrentUserId().test {
                assertThat(awaitItem()).isEqualTo(-1L)
                dataStore.updateCurrentUserId(3)
                assertThat(awaitItem()).isEqualTo(3L)
                dataStore.updateCurrentUserId(7)
                assertThat(awaitItem()).isEqualTo(7L)
            }
        }

    @Test
    fun givenStoredUser_whenCreatingDataStore_thenEmitsPersistedId() =
        runTest {
            AuthPreferenceDataStore(preferences).updateCurrentUserId(3)

            AuthPreferenceDataStore(preferences).observeCurrentUserId().test {
                assertThat(awaitItem()).isEqualTo(3L)
            }
        }

    @Test
    fun givenStoredUser_whenDeletingUserPreferences_thenEmitsMinusOne() =
        runTest {
            val dataStore = AuthPreferenceDataStore(preferences)
            dataStore.updateCurrentUserId(3)

            dataStore.observeCurrentUserId().test {
                assertThat(awaitItem()).isEqualTo(3L)
                dataStore.deleteUserPreferences()
                assertThat(awaitItem()).isEqualTo(-1L)
            }
        }

    @Test
    fun givenUpdatedUserId_whenObserving_thenPersistedIdMatchesEmittedId() =
        runTest {
            val dataStore = AuthPreferenceDataStore(preferences)

            dataStore.observeCurrentUserId().test {
                assertThat(awaitItem()).isEqualTo(-1L)
                dataStore.updateCurrentUserId(5)
                assertThat(awaitItem()).isEqualTo(5L)
                assertThat(dataStore.getCurrentUserId()).isEqualTo(5L)
            }
        }
}
