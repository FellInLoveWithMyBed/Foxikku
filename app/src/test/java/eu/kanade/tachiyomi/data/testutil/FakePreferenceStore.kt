package eu.kanade.tachiyomi.data.testutil

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * In-memory PreferenceStore for JVM unit tests. All Preference objects for one key share the
 * stored value, and changes() emits after set or delete.
 */
class FakePreferenceStore : PreferenceStore {

    private val values = mutableMapOf<String, Any?>()
    private val flows = mutableMapOf<String, MutableStateFlow<Any?>>()

    private fun keyFlow(key: String): MutableStateFlow<Any?> =
        flows.getOrPut(key) { MutableStateFlow(values[key]) }

    override fun getString(key: String, defaultValue: String): Preference<String> =
        TypedPreference(key, defaultValue, { it as? String ?: defaultValue }, { it })

    override fun getLong(key: String, defaultValue: Long): Preference<Long> =
        TypedPreference(key, defaultValue, { it as? Long ?: defaultValue }, { it })

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        TypedPreference(key, defaultValue, { it as? Int ?: defaultValue }, { it })

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        TypedPreference(key, defaultValue, { it as? Float ?: defaultValue }, { it })

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        TypedPreference(key, defaultValue, { it as? Boolean ?: defaultValue }, { it })

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        TypedPreference(key, defaultValue, { it as? Set<String> ?: defaultValue }, { it.toSet() })

    override fun <T> getObject(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = TypedPreference(
        key = key,
        default = defaultValue,
        read = { raw -> (raw as? String)?.let(deserializer) ?: defaultValue },
        write = serializer,
    )

    override fun getAll(): Map<String, *> = values.toMap()

    private inner class TypedPreference<T>(
        private val key: String,
        private val default: T,
        private val read: (Any?) -> T,
        private val write: (T) -> Any?,
    ) : Preference<T> {

        override fun key(): String = key

        override fun get(): T = read(values[key])

        override fun set(value: T) {
            val stored = write(value)
            values[key] = stored
            keyFlow(key).value = stored
        }

        override fun isSet(): Boolean = key in values

        override fun delete() {
            values.remove(key)
            keyFlow(key).value = null
        }

        override fun defaultValue(): T = default

        override fun changes(): Flow<T> = keyFlow(key).map(read)

        override fun stateIn(scope: CoroutineScope): StateFlow<T> {
            return changes().stateIn(scope, SharingStarted.Eagerly, get())
        }
    }
}
