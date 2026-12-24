package cat.xlagunas.user.auth

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class AuthPreferenceDataStoreTest {
    private val coreRule = CoreTestRule()

    private val settings = InMemoryKeyValueStore()

    @Test
    fun givenNoStoredUser_whenObservingCurrentUserId_thenEmitsMinusOne() =
        coreRule.wrap {
            runTest {
                val dataStore = AuthPreferenceDataStore(settings)

                dataStore.observeCurrentUserId().test {
                    assertThat(awaitItem()).isEqualTo(-1L)
                }
            }
        }

    @Test
    fun givenNoStoredUser_whenUpdatingUserIdTwice_thenEmitsMinusOneThenEachId() =
        coreRule.wrap {
            runTest {
                val dataStore = AuthPreferenceDataStore(settings)

                dataStore.observeCurrentUserId().test {
                    assertThat(awaitItem()).isEqualTo(-1L)
                    dataStore.updateCurrentUserId(3)
                    assertThat(awaitItem()).isEqualTo(3L)
                    dataStore.updateCurrentUserId(7)
                    assertThat(awaitItem()).isEqualTo(7L)
                }
            }
        }

    @Test
    fun givenStoredUser_whenCreatingDataStore_thenEmitsPersistedId() =
        coreRule.wrap {
            runTest {
                AuthPreferenceDataStore(settings).updateCurrentUserId(3)

                AuthPreferenceDataStore(settings).observeCurrentUserId().test {
                    assertThat(awaitItem()).isEqualTo(3L)
                }
            }
        }

    @Test
    fun givenStoredUser_whenDeletingUserPreferences_thenEmitsMinusOne() =
        coreRule.wrap {
            runTest {
                val dataStore = AuthPreferenceDataStore(settings)
                dataStore.updateCurrentUserId(3)

                dataStore.observeCurrentUserId().test {
                    assertThat(awaitItem()).isEqualTo(3L)
                    dataStore.deleteUserPreferences()
                    assertThat(awaitItem()).isEqualTo(-1L)
                }
            }
        }

    @Test
    fun givenUpdatedUserId_whenObserving_thenPersistedIdMatchesEmittedId() =
        coreRule.wrap {
            runTest {
                val dataStore = AuthPreferenceDataStore(settings)

                dataStore.observeCurrentUserId().test {
                    assertThat(awaitItem()).isEqualTo(-1L)
                    dataStore.updateCurrentUserId(5)
                    assertThat(awaitItem()).isEqualTo(5L)
                    assertThat(dataStore.getCurrentUserId()).isEqualTo(5L)
                }
            }
        }
}
