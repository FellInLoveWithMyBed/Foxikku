// FOX --> in-app progress banner, ported from Anikku (backup restore)
package eu.kanade.tachiyomi.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BackupRestoreStatus {
    private val mutableProgress = MutableStateFlow<Float?>(null)

    /** Progress from 0 to 1 while a restore runs. Null when no restore runs. */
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
