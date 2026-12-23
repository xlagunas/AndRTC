package cat.xlagunas.core.persistence

import cat.xlagunas.test.utils.KeyValueStoreContract
import kotlin.test.AfterTest

class UserDefaultsKeyValueStoreTest : KeyValueStoreContract() {
    private val store = UserDefaultsKeyValueStore("cat.xlagunas.core.tests").apply { clear() }

    override fun createStore(): KeyValueStore = store

    @AfterTest
    fun tearDown() = store.clear()
}
