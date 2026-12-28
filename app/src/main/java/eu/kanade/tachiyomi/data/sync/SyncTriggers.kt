// FOX --> sync triggers: start a sync when the user-enabled trigger fires.
package eu.kanade.tachiyomi.data.sync

import android.app.Application
import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.sync.models.SyncTriggerOptions
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SyncTriggers {
    fun onChapterSeen() = onChapterSeen(Injekt.get<Application>())

    fun onChapterSeen(context: Context) = trigger(context, SyncTriggerOptions::syncOnChapterSeen)

    fun onChapterOpen(context: Context) = trigger(context, SyncTriggerOptions::syncOnChapterOpen)

    fun onAppStart(context: Context) = trigger(context, SyncTriggerOptions::syncOnAppStart)

    fun onAppResume(context: Context) = trigger(context, SyncTriggerOptions::syncOnAppResume)

    private fun trigger(context: Context, selector: (SyncTriggerOptions) -> Boolean) {
        val syncPreferences = Injekt.get<SyncPreferences>()
        if (isTriggerEnabled(syncPreferences, selector)) {
            SyncDataJob.startNow(context)
        }
    }

    internal fun isTriggerEnabled(
        syncPreferences: SyncPreferences,
        selector: (SyncTriggerOptions) -> Boolean,
    ): Boolean = syncPreferences.isSyncEnabled() && selector(syncPreferences.getSyncTriggerOptions())
}
// FOX <--
