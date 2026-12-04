package cat.xlagunas.viv.home

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.VivDatabase
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.recordStates
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import com.google.gson.Gson
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The home screen wired by hand with its production classes. Only HTTP ([FakeBackend]) and
 * navigation are fakes. The ViewModel's coroutines run on CoreTestRule's unconfined test
 * dispatchers, but Room re-runs its Flow queries asynchronously when a table changes, so wait
 * with the bounded `await...` helpers. [close] stops the recorders made with [record], clears the
 * ViewModels (cancelling their coroutines) and closes the database.
 */
class MainCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()

    val navigator = RecordingNavigator()

    // Same preferences file as ApplicationModule.provideSharedPreference.
    private val sharedPreferences = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)
    private val dataStore: AuthDataStore = AuthPreferenceDataStore(sharedPreferences)

    // Main-thread queries are allowed because the unconfined test dispatchers run Room calls on
    // the calling (test) thread.
    val database: VivDatabase =
        Room.inMemoryDatabaseBuilder(context, VivDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    private val retrofit =
        HttpClientFactory.retrofit(
            backend.url,
            HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(dataStore))),
            Gson(),
        )

    private val viewModelStore = ViewModelStore()
    private val recorders = CopyOnWriteArrayList<StateRecorder<*>>()

    private val authenticationRepository =
        AuthenticationRepositoryImpl(
            retrofit.create(AuthenticationApi::class.java),
            database.userDao(),
            UserConverter(),
            rule.dispatchers,
            dataStore,
            database,
            sharedPreferences,
        )

    fun mainViewModel(): MainViewModel {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V =
                    modelClass.cast(MainViewModel(authenticationRepository, navigator))!!
            }
        return ViewModelProvider(viewModelStore, factory)[MainViewModel::class.java]
    }

    /** Records [source] like [recordStates]; [close] stops the recorder. */
    fun <T> record(source: LiveData<T>): StateRecorder<T> = recordStates(source).also { recorders.add(it) }

    fun givenLoggedInUser(id: Long = 3) {
        database.userDao().insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null))
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun logoutUserRow() {
        database.userDao().deleteData()
    }

    fun close() {
        recorders.forEach { it.close() }
        viewModelStore.clear()
        database.close()
    }
}
