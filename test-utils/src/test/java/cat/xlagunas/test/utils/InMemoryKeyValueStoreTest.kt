package cat.xlagunas.test.utils

class InMemoryKeyValueStoreTest : KeyValueStoreContract() {
    override fun createStore() = InMemoryKeyValueStore()
}
