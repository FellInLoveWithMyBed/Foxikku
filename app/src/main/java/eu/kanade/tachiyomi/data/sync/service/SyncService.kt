// FOX -->
package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.withPrivateKeys
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SyncData(
    val deviceId: String = "",
    val backup: Backup? = null,
)

abstract class SyncService(
    val context: Context,
    val json: Json,
    val syncPreferences: SyncPreferences,
) {
    abstract suspend fun doSync(syncData: SyncData): Backup?

    /**
     * Merges the local and remote sync data into a single backup.
     */
    protected fun mergeSyncData(localSyncData: SyncData, remoteSyncData: SyncData): SyncData {
        val localBackup = localSyncData.backup
        val remoteBackup = remoteSyncData.backup

        val mergedMangaCategories = mergeCategoriesLists(
            localBackup?.backupCategories,
            remoteBackup?.backupCategories,
        )
        val mergedAnimeCategories = mergeCategoriesLists(
            localBackup?.backupAnimeCategories,
            remoteBackup?.backupAnimeCategories,
        )

        val mergedMangaList = mergeMangaLists(
            localBackup?.backupManga,
            remoteBackup?.backupManga,
            localBackup?.backupCategories ?: emptyList(),
            remoteBackup?.backupCategories ?: emptyList(),
            mergedMangaCategories,
        )
        val mergedAnimeList = mergeAnimeLists(
            localBackup?.backupAnime,
            remoteBackup?.backupAnime,
            localBackup?.backupAnimeCategories ?: emptyList(),
            remoteBackup?.backupAnimeCategories ?: emptyList(),
            mergedAnimeCategories,
        )

        val mergedSources = mergeSources(localBackup?.backupSources, remoteBackup?.backupSources)
        val mergedAnimeSources = mergeAnimeSources(
            localBackup?.backupAnimeSources,
            remoteBackup?.backupAnimeSources,
        )
        val mergedPreferences = mergePreferences(
            localBackup?.backupPreferences,
            // FOX --> ported from Anikku: the merged list is uploaded again, so secrets must not stay there under
            // their old plain keys when this device does not sync private settings
            remoteBackup?.backupPreferences?.withPrivateKeys(
                keepLegacy = syncPreferences.getSyncSettings().privateSettings,
            ),
            // FOX <--
        )
        val mergedSourcePreferences = mergeSourcePreferences(
            localBackup?.backupSourcePreferences,
            remoteBackup?.backupSourcePreferences,
        )

        val mergedBackup = Backup(
            backupManga = mergedMangaList,
            backupCategories = mergedMangaCategories,
            backupSources = mergedSources,
            backupPreferences = mergedPreferences,
            backupSourcePreferences = mergedSourcePreferences,
            backupMangaExtensionRepo = localBackup?.backupMangaExtensionRepo
                ?: remoteBackup?.backupMangaExtensionRepo
                ?: emptyList(),

            isLegacy = false,
            backupAnime = mergedAnimeList,
            backupAnimeCategories = mergedAnimeCategories,
            backupAnimeSources = mergedAnimeSources,
            backupExtensions = localBackup?.backupExtensions ?: remoteBackup?.backupExtensions ?: emptyList(),
            backupAnimeExtensionStores = localBackup?.backupAnimeExtensionStores
                ?: remoteBackup?.backupAnimeExtensionStores
                ?: emptyList(),
            backupCustomButton = localBackup?.backupCustomButton
                ?: remoteBackup?.backupCustomButton
                ?: emptyList(),
            backupSavedSearches = mergeSavedSearches(
                localBackup?.backupSavedSearches,
                remoteBackup?.backupSavedSearches,
            ),
            backupFeeds = mergeFeeds(localBackup?.backupFeeds, remoteBackup?.backupFeeds),
        )

        return SyncData(
            deviceId = syncPreferences.uniqueDeviceID(),
            backup = mergedBackup,
        )
    }

    private fun mergeMangaLists(
        localList: List<BackupManga>?,
        remoteList: List<BackupManga>?,
        localCategories: List<BackupCategory>,
        remoteCategories: List<BackupCategory>,
        mergedCategories: List<BackupCategory>,
    ): List<BackupManga> {
        // Source + url identifies an entry. Title and author can change on one device.
        fun key(manga: BackupManga) = "${manga.source}|${manga.url}"

        val localMap = localList.orEmpty().associateBy { key(it) }
        val remoteMap = remoteList.orEmpty().associateBy { key(it) }
        val localCategoriesByOrder = localCategories.associateBy { it.order }
        val remoteCategoriesByOrder = remoteCategories.associateBy { it.order }
        val mergedCategoriesByName = mergedCategories.associateBy { it.name }

        fun remapCategories(manga: BackupManga, categories: Map<Long, BackupCategory>): BackupManga {
            return manga.copy(
                categories = manga.categories.mapNotNull { order ->
                    categories[order]?.let { mergedCategoriesByName[it.name]?.order }
                },
            )
        }

        return (localMap.keys + remoteMap.keys).distinct().mapNotNull { compositeKey ->
            val local = localMap[compositeKey]
            val remote = remoteMap[compositeKey]

            when {
                local != null && remote == null -> remapCategories(local, localCategoriesByOrder)

                local == null && remote != null -> remapCategories(remote, remoteCategoriesByOrder)

                local != null && remote != null -> {
                    // FOX --> a tie on version is decided by the last change, so a newer edit on one device
                    // is not overwritten by an older edit on the other device
                    val localWins = localWins(
                        localVersion = local.version,
                        localModifiedAt = local.lastModifiedAt,
                        remoteVersion = remote.version,
                        remoteModifiedAt = remote.lastModifiedAt,
                    )
                    val merged = if (localWins) {
                        remapCategories(local, localCategoriesByOrder)
                    } else {
                        remapCategories(remote, remoteCategoriesByOrder)
                    }
                    val other = if (localWins) remote else local
                    val otherCategories = if (localWins) {
                        remoteCategoriesByOrder
                    } else {
                        localCategoriesByOrder
                    }
                    // FOX <--

                    // The version alone can undo an add or a removal made later on the other device.
                    if ((other.favoriteModifiedAt ?: 0L) > (merged.favoriteModifiedAt ?: 0L)) {
                        merged.favorite = other.favorite
                        merged.favoriteModifiedAt = other.favoriteModifiedAt
                        merged.dateAdded = other.dateAdded
                        merged.categories = remapCategories(other, otherCategories).categories
                    }
                    merged
                }

                else -> null
            }
        }
    }

    private fun mergeAnimeLists(
        localList: List<BackupAnime>?,
        remoteList: List<BackupAnime>?,
        localCategories: List<BackupCategory>,
        remoteCategories: List<BackupCategory>,
        mergedCategories: List<BackupCategory>,
    ): List<BackupAnime> {
        // Source + url identifies an entry. Title and author can change on one device.
        fun key(anime: BackupAnime) = "${anime.source}|${anime.url}"

        val localMap = localList.orEmpty().associateBy { key(it) }
        val remoteMap = remoteList.orEmpty().associateBy { key(it) }
        val localCategoriesByOrder = localCategories.associateBy { it.order }
        val remoteCategoriesByOrder = remoteCategories.associateBy { it.order }
        val mergedCategoriesByName = mergedCategories.associateBy { it.name }

        fun remapCategories(anime: BackupAnime, categories: Map<Long, BackupCategory>): BackupAnime {
            // BackupAnime is not a data class, so change the categories in place
            anime.categories = anime.categories.mapNotNull { order ->
                categories[order]?.let { mergedCategoriesByName[it.name]?.order }
            }
            return anime
        }

        return (localMap.keys + remoteMap.keys).distinct().mapNotNull { compositeKey ->
            val local = localMap[compositeKey]
            val remote = remoteMap[compositeKey]

            when {
                local != null && remote == null -> remapCategories(local, localCategoriesByOrder)

                local == null && remote != null -> remapCategories(remote, remoteCategoriesByOrder)

                local != null && remote != null -> {
                    val localWins = localWins(
                        localVersion = local.version,
                        localModifiedAt = local.lastModifiedAt,
                        remoteVersion = remote.version,
                        remoteModifiedAt = remote.lastModifiedAt,
                    )
                    val merged = if (localWins) {
                        remapCategories(local, localCategoriesByOrder)
                    } else {
                        remapCategories(remote, remoteCategoriesByOrder)
                    }
                    val other = if (localWins) remote else local
                    val otherCategories = if (localWins) {
                        remoteCategoriesByOrder
                    } else {
                        localCategoriesByOrder
                    }

                    if ((other.favoriteModifiedAt ?: 0L) > (merged.favoriteModifiedAt ?: 0L)) {
                        merged.favorite = other.favorite
                        merged.favoriteModifiedAt = other.favoriteModifiedAt
                        merged.dateAdded = other.dateAdded
                        merged.categories = remapCategories(other, otherCategories).categories
                    }
                    merged
                }

                else -> null
            }
        }
    }

    /**
     * Both devices bump the version when they change the same entry, so equal versions are decided by the last
     * change. With the same version and change time, the local entry wins.
     */
    private fun localWins(
        localVersion: Long,
        localModifiedAt: Long,
        remoteVersion: Long,
        remoteModifiedAt: Long,
    ): Boolean {
        if (localVersion != remoteVersion) return localVersion > remoteVersion
        return localModifiedAt >= remoteModifiedAt
    }

    private fun mergeCategoriesLists(
        localCategories: List<BackupCategory>?,
        remoteCategories: List<BackupCategory>?,
    ): List<BackupCategory> {
        if (localCategories == null) return remoteCategories ?: emptyList()
        if (remoteCategories == null) return localCategories

        val merged = mutableMapOf<String, BackupCategory>()
        localCategories.forEach { merged[it.name] = it }
        remoteCategories.forEach { remote ->
            val local = merged[remote.name]
            if (local == null || remote.order > local.order) {
                merged[remote.name] = remote
            }
        }
        return merged.values.toList()
    }

    private fun mergeSources(
        localSources: List<BackupSource>?,
        remoteSources: List<BackupSource>?,
    ): List<BackupSource> {
        val merged = mutableMapOf<Long, BackupSource>()
        remoteSources.orEmpty().forEach { merged[it.sourceId] = it }
        localSources.orEmpty().forEach { merged[it.sourceId] = it }
        return merged.values.toList()
    }

    private fun mergeAnimeSources(
        localSources: List<BackupAnimeSource>?,
        remoteSources: List<BackupAnimeSource>?,
    ): List<BackupAnimeSource> {
        val merged = mutableMapOf<Long, BackupAnimeSource>()
        remoteSources.orEmpty().forEach { merged[it.sourceId] = it }
        localSources.orEmpty().forEach { merged[it.sourceId] = it }
        return merged.values.toList()
    }

    private fun mergePreferences(
        localPreferences: List<BackupPreference>?,
        remotePreferences: List<BackupPreference>?,
    ): List<BackupPreference> {
        // The settings of this device win, so a sync cannot change them without the user.
        val merged = mutableMapOf<String, BackupPreference>()
        remotePreferences.orEmpty().forEach { merged[it.key] = it }
        localPreferences.orEmpty().forEach { merged[it.key] = it }
        return merged.values.toList()
    }

    private fun mergeSourcePreferences(
        localPreferences: List<BackupSourcePreferences>?,
        remotePreferences: List<BackupSourcePreferences>?,
    ): List<BackupSourcePreferences> {
        val merged = mutableMapOf<String, BackupSourcePreferences>()
        remotePreferences.orEmpty().forEach { merged[it.sourceKey] = it }
        localPreferences.orEmpty().forEach { merged[it.sourceKey] = it }
        return merged.values.toList()
    }

    private fun mergeSavedSearches(
        localSavedSearches: List<BackupSavedSearch>?,
        remoteSavedSearches: List<BackupSavedSearch>?,
    ): List<BackupSavedSearch> {
        return (localSavedSearches.orEmpty() + remoteSavedSearches.orEmpty()).distinctBy { savedSearch ->
            listOf(
                savedSearch.source.toString(),
                savedSearch.name,
                savedSearch.query,
                savedSearch.filterList.ifBlank { "[]" },
            )
        }
    }

    private fun mergeFeeds(
        localFeeds: List<BackupFeed>?,
        remoteFeeds: List<BackupFeed>?,
    ): List<BackupFeed> {
        return (localFeeds.orEmpty() + remoteFeeds.orEmpty()).distinctBy { feed ->
            val savedSearch = feed.savedSearch
            listOf(
                feed.source.toString(),
                feed.global.toString(),
                savedSearch?.name.orEmpty(),
                savedSearch?.query.orEmpty(),
                savedSearch?.filterList.orEmpty().ifBlank { "[]" },
            )
        }
    }
}
// FOX <--
