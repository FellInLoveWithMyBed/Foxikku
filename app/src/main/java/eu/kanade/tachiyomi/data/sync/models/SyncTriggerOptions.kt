// FOX -->
package eu.kanade.tachiyomi.data.sync.models

import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.sync_on_app_resume
import tachiyomi.i18n.fox.sync_on_app_start
import tachiyomi.i18n.fox.sync_on_chapter_open
import tachiyomi.i18n.fox.sync_on_chapter_seen

data class SyncTriggerOptions(
    val syncOnChapterSeen: Boolean = false,
    val syncOnChapterOpen: Boolean = false,
    val syncOnAppStart: Boolean = false,
    val syncOnAppResume: Boolean = false,
) {
    fun asBooleanArray() = booleanArrayOf(
        syncOnChapterSeen,
        syncOnChapterOpen,
        syncOnAppStart,
        syncOnAppResume,
    )

    fun anyEnabled() = syncOnChapterSeen ||
        syncOnChapterOpen ||
        syncOnAppStart ||
        syncOnAppResume

    companion object {
        val mainOptions = persistentListOf(
            Entry(
                label = FXMR.strings.sync_on_chapter_seen,
                getter = SyncTriggerOptions::syncOnChapterSeen,
                setter = { options, enabled -> options.copy(syncOnChapterSeen = enabled) },
            ),
            Entry(
                label = FXMR.strings.sync_on_chapter_open,
                getter = SyncTriggerOptions::syncOnChapterOpen,
                setter = { options, enabled -> options.copy(syncOnChapterOpen = enabled) },
            ),
            Entry(
                label = FXMR.strings.sync_on_app_start,
                getter = SyncTriggerOptions::syncOnAppStart,
                setter = { options, enabled -> options.copy(syncOnAppStart = enabled) },
            ),
            Entry(
                label = FXMR.strings.sync_on_app_resume,
                getter = SyncTriggerOptions::syncOnAppResume,
                setter = { options, enabled -> options.copy(syncOnAppResume = enabled) },
            ),
        )

        fun fromBooleanArray(array: BooleanArray) = SyncTriggerOptions(
            syncOnChapterSeen = array[0],
            syncOnChapterOpen = array[1],
            syncOnAppStart = array[2],
            syncOnAppResume = array[3],
        )
    }

    data class Entry(
        val label: StringResource,
        val getter: (SyncTriggerOptions) -> Boolean,
        val setter: (SyncTriggerOptions, Boolean) -> SyncTriggerOptions,
        val enabled: (SyncTriggerOptions) -> Boolean = { true },
    )
}
// FOX <--
