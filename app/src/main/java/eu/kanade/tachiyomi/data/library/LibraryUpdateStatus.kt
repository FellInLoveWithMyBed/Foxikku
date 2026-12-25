// FOX -->
// In-app library update progress, ported from Komikku's LibraryUpdateStatus.
//
// The library update runs in a worker, away from the UI. The notifiers report the progress of
// each entry here, and the app banners show it while the app is open.
package eu.kanade.tachiyomi.data.library

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LibraryUpdateStatus {
    private val mutableProgress = MutableStateFlow<Float?>(null)

    /** Progress from 0 to 1 while an update runs. Null when no update runs. */
    val progress: StateFlow<Float?> = mutableProgress.asStateFlow()

    fun updateProgress(value: Float) {
        mutableProgress.value = value.coerceIn(0f, 1f)
    }

    fun stop() {
        mutableProgress.value = null
    }
}
// FOX <--
