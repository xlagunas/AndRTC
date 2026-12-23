package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import cat.xlagunas.core.persistence.KeyValueStore
import kotlin.test.Test

/**
 * Behaviour every [KeyValueStore] must have. Subclass it once per implementation, so the
 * in-memory fake used by the core tests stays faithful to the real stores.
 */
abstract class KeyValueStoreContract {
    abstract fun createStore(): KeyValueStore

    @Test
    fun givenEmptyStore_whenRead_thenDefaultsAreReturned() {
        val store = createStore()

        assertThat(store.getString("s")).isNull()
        assertThat(store.getLong("l", -1L)).isEqualTo(-1L)
        assertThat(store.getBoolean("b", true)).isTrue()
        assertThat("s" in store).isFalse()
    }

    @Test
    fun givenValuesWritten_whenRead_thenValuesAreReturned() {
        val store = createStore()

        store.putString("s", "value")
        store.putLong("l", 42L)
        store.putBoolean("b", true)

        assertThat(store.getString("s")).isEqualTo("value")
        assertThat(store.getLong("l", 0L)).isEqualTo(42L)
        assertThat(store.getBoolean("b", false)).isTrue()
        assertThat("s" in store).isTrue()
    }

    @Test
    fun givenValueWritten_whenOverwritten_thenLatestValueIsReturned() {
        val store = createStore()

        store.putLong("l", 1L)
        store.putLong("l", 2L)

        assertThat(store.getLong("l", 0L)).isEqualTo(2L)
    }

    @Test
    fun givenValues_whenOneRemoved_thenOnlyThatKeyIsGone() {
        val store = createStore()
        store.putString("keep", "a")
        store.putString("drop", "b")

        store.remove("drop")

        assertThat("drop" in store).isFalse()
        assertThat(store.getString("drop")).isNull()
        assertThat(store.getString("keep")).isEqualTo("a")
    }

    @Test
    fun givenValues_whenCleared_thenEveryKeyIsGone() {
        val store = createStore()
        store.putString("s", "a")
        store.putLong("l", 1L)
        store.putBoolean("b", true)

        store.clear()

        assertThat("s" in store).isFalse()
        assertThat("l" in store).isFalse()
        assertThat("b" in store).isFalse()
    }
}
