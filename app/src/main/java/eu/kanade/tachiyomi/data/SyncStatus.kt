// FOX --> in-app progress banner, ported from Anikku (library sync)
package eu.kanade.tachiyomi.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SyncStatus {
    private val mutableProgress = MutableStateFlow<Float?>(null)

    /** Progress from 0 to 1 while a sync runs. Null when no sync runs. */
    val progress: StateFlow<Float?> = mutableProgress.asStateFlow()

    fun start() {
        mutableProgress.value = 0f
    }

    fun updateProgress(value: Float) {
        mutableProgress.value = value.coerceIn(0f, 1f)
    }

    fun stop() {
        mutableProgress.value = null
    }
}
// FOX <--
