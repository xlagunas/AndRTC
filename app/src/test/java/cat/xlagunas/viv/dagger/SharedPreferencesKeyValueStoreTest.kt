package cat.xlagunas.viv.dagger

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.test.utils.KeyValueStoreContract
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SharedPreferencesKeyValueStoreTest : KeyValueStoreContract() {
    override fun createStore(): KeyValueStore = ApplicationModule().provideKeyValueStore(ApplicationProvider.getApplicationContext())
}
