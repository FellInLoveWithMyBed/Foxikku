package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

// FOX --> feed backup/restore, ported from Anikku
@Serializable
data class BackupFeed(
    @ProtoNumber(1) val source: Long = 0,
    @ProtoNumber(2) val global: Boolean = true,
    @ProtoNumber(9) val savedSearch: BackupSavedSearch? = null,
)

val backupFeedMapper: (Long, Boolean, Long?, String?, String?, String?) -> BackupFeed =
    { source, global, savedSearch, name, query, filtersJson ->
        BackupFeed(
            source = source,
            global = global,
            savedSearch = if (savedSearch != null && name != null) {
                BackupSavedSearch(
                    name = name,
                    query = query.orEmpty(),
                    filterList = filtersJson ?: "[]",
                    source = source,
                )
            } else {
                null
            },
        )
    }
// FOX <--
