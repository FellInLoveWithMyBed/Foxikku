package eu.kanade.core.preference

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import tachiyomi.core.common.preference.Preference

class PreferenceMutableState<T>(
    private val preference: Preference<T>,
    scope: CoroutineScope,
) : MutableState<T> {

    // FOX --> the value comes from Preference<T> erased, so T is not checked at runtime.
    // Never keep or return a null when the preference has a fallback, or the first non-null
    // consumer of the state crashes (manga source browse toolbar, 28 Dec 2026).
    private val state = mutableStateOf(preference.get() ?: preference.defaultValue())

    init {
        preference.changes()
            .onEach { state.value = it ?: preference.defaultValue() }
            .launchIn(scope)
    }

    override var value: T
        get() = state.value ?: preference.defaultValue()
        set(value) {
            preference.set(value)
        }

    override fun component1(): T {
        // FOX <--
        return value
    }

    override fun component2(): (T) -> Unit {
        return preference::set
    }
}

fun <T> Preference<T>.asState(scope: CoroutineScope) = PreferenceMutableState(this, scope)
