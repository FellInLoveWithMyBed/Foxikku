// FOX -->
package eu.kanade.tachiyomi.data.sync

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.sync.models.SyncSettings
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.sync.service.SyncData
import eu.kanade.tachiyomi.data.sync.service.SyncYomiSyncService
import eu.kanade.tachiyomi.data.sync.service.WebDavSyncService
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.IOException
import java.util.Date

/**
 * A manager to handle synchronization tasks in the app, such as updating
 * sync preferences and performing synchronization with a remote server.
 */
class SyncManager(
    private val context: Context,
    private val syncPreferences: SyncPreferences = Injekt.get(),
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId = Injekt.get(),
    private val getAnimeByUrlAndSourceId: GetAnimeByUrlAndSourceId = Injekt.get(),
    // FOX --> ported from Komikku: reset the sync flag, and unfavorite entries removed on another device
    private val mangaHandler: MangaDatabaseHandler = Injekt.get(),
    private val animeHandler: AnimeDatabaseHandler = Injekt.get(),
    private val mangaRepository: MangaRepository = Injekt.get(),
    private val animeRepository: AnimeRepository = Injekt.get(),
    // FOX <--
    private var json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    },
    // FOX --> seams for the JVM unit tests; the defaults are the app behavior
    private val notifier: SyncNotifier = SyncNotifier(context),
    private val protoBuf: ProtoBuf = Injekt.get(),
    private val localBackupProvider: (suspend (BackupOptions) -> Backup)? = null,
    private val restoreStarter: ((File, RestoreOptions) -> Unit)? = null,
    // FOX --> waits for a running sync restore, so a new sync does not overwrite its data
    private val awaitRestore: suspend () -> Unit = { BackupRestoreJob.awaitIdle(context) },
    // FOX <--
) {
    enum class SyncService(val value: Int) {
        NONE(0),
        SYNCYOMI(1),
        GOOGLE_DRIVE(2),
        WEBDAV(3),
        ;

        companion object {
            fun fromInt(value: Int) = entries.firstOrNull { it.value == value } ?: NONE
        }
    }

    /**
     * Syncs data with a sync service.
     *
     * It builds a backup of the local library, merges it with the remote one and
     * restores the entries that are new or changed on the other device.
     */
    suspend fun syncData(onProgress: (Float) -> Unit = {}) {
        // FOX --> the restore of the previous sync must finish before this sync reads or writes data
        awaitRestore()
        // FOX <--

        // FOX --> ported from Komikku: reset isSyncing in case it was left over or failed syncing during restore
        mangaHandler.await(inTransaction = true) {
            mangasQueries.resetIsSyncing()
            chaptersQueries.resetIsSyncing()
        }
        animeHandler.await(inTransaction = true) {
            animesQueries.resetIsSyncing()
            episodesQueries.resetIsSyncing()
        }
        // FOX <--

        val syncOptions = syncPreferences.getSyncSettings()
        val backupOptions = BackupOptions(
            libraryEntries = syncOptions.libraryEntries,
            categories = syncOptions.categories,
            chapters = syncOptions.chapters,
            tracking = syncOptions.tracking,
            history = syncOptions.history,
            readEntries = syncOptions.readEntries,
            appSettings = syncOptions.appSettings,
            extensionStores = syncOptions.extensionStores,
            customButton = syncOptions.customButtons,
            sourceSettings = syncOptions.sourceSettings,
            privateSettings = syncOptions.privateSettings,
        )

        logcat(LogPriority.DEBUG) { "Begin create backup" }
        val localBackup = localBackupProvider?.invoke(backupOptions) ?: createLocalBackup(backupOptions)
        logcat(LogPriority.DEBUG) { "End create backup" }
        // FOX --> in-app progress banner
        onProgress(0.25f)
        // FOX <--

        val syncData = SyncData(
            deviceId = syncPreferences.uniqueDeviceID(),
            backup = localBackup,
        )

        val syncService = when (val service = SyncService.fromInt(syncPreferences.syncService().get())) {
            SyncService.SYNCYOMI -> {
                SyncYomiSyncService(context, json, syncPreferences, notifier, protoBuf)
            }

            SyncService.WEBDAV -> {
                WebDavSyncService(context, json, syncPreferences, notifier, protoBuf)
            }

            else -> {
                logcat(LogPriority.ERROR) { "Invalid sync service type: $service" }
                null
            }
        }

        val remoteBackup = syncService?.doSync(syncData)

        if (remoteBackup == null) {
            logcat(LogPriority.DEBUG) { "Skip restore due to network issues" }
            return
        }
        // FOX --> in-app progress banner
        onProgress(0.5f)
        // FOX <--

        if (remoteBackup === localBackup) {
            // nothing changed
            syncPreferences.lastSyncTimestamp().set(Date().time)
            notifier.showSyncSuccess(null)
            onProgress(1f)
            return
        }

        // Stop the sync early if the remote backup is empty. With library entries off, the backup has no
        // entries on purpose, so the other synced settings can still sync.
        if (
            syncOptions.libraryEntries &&
            remoteBackup.backupManga.isEmpty() &&
            remoteBackup.backupAnime.isEmpty()
        ) {
            notifier.showSyncError(null)
            onProgress(1f)
            return
        }

        val localHasEntries = localBackup.backupManga.isNotEmpty() || localBackup.backupAnime.isNotEmpty()

        // Check if it's the first sync based on lastSyncTimestamp
        if (syncPreferences.lastSyncTimestamp().get() == 0L && localHasEntries) {
            // First sync: no need to restore data, the remote data was just written
            syncPreferences.lastSyncTimestamp().set(Date().time)
            notifier.showSyncSuccess(null)
            onProgress(1f)
            return
        }

        val (changedManga, changedAnime) = findChangedFavorites(remoteBackup)

        // FOX --> ported from Komikku: removals from the library are library entries too, which this device may not
        // sync. Only entries that the remote backup holds as not in the library are changed here.
        if (syncOptions.libraryEntries) {
            removeFromLocalLibrary(
                nonFavoriteManga = remoteBackup.backupManga.filter { !it.favorite },
                nonFavoriteAnime = remoteBackup.backupAnime.filter { !it.favorite },
                getMangaByUrlAndSourceId = getMangaByUrlAndSourceId,
                getAnimeByUrlAndSourceId = getAnimeByUrlAndSourceId,
                mangaRepository = mangaRepository,
                animeRepository = animeRepository,
            )
        }
        // FOX <--

        val savedSearchesOrFeedsChanged =
            remoteBackup.backupSavedSearches != localBackup.backupSavedSearches ||
                remoteBackup.backupFeeds != localBackup.backupFeeds

        // Nothing to restore, the remote data was updated only
        if (changedManga.isEmpty() && changedAnime.isEmpty() && !savedSearchesOrFeedsChanged) {
            syncPreferences.lastSyncTimestamp().set(Date().time)
            notifier.showSyncSuccess(null)
            onProgress(1f)
            return
        }

        val restoreBackup = localBackup.copy(
            // FOX --> ported from Komikku: drop the parts of an entry that this device does not sync
            backupManga = changedManga.onEach { it.dropPartsNotSynced(syncOptions) },
            backupAnime = changedAnime.onEach { it.dropPartsNotSynced(syncOptions) },
            backupCategories = remoteBackup.backupCategories,
            backupAnimeCategories = remoteBackup.backupAnimeCategories,
            backupSources = remoteBackup.backupSources,
            backupAnimeSources = remoteBackup.backupAnimeSources,
            backupPreferences = localBackup.backupPreferences,
            // The remote device may sync private settings even when this one doesn't
            backupSourcePreferences = remoteBackup.backupSourcePreferences.map {
                it.copy(prefs = it.prefs.withoutPrivate(syncOptions.privateSettings))
            },
            // FOX <--
            backupMangaExtensionRepo = remoteBackup.backupMangaExtensionRepo,
            backupExtensions = remoteBackup.backupExtensions,
            backupAnimeExtensionStores = remoteBackup.backupAnimeExtensionStores,
            backupCustomButton = remoteBackup.backupCustomButton,
            backupSavedSearches = remoteBackup.backupSavedSearches,
            backupFeeds = remoteBackup.backupFeeds,
        )

        val restoreFile = writeSyncDataToCache(restoreBackup)
        logcat(LogPriority.DEBUG) { "Got Backup file: $restoreFile" }
        if (restoreFile != null) {
            // FOX --> the restore follows the sync settings
            val options = syncOptions.toRestoreOptions()
            // FOX <--
            if (restoreStarter != null) {
                restoreStarter.invoke(restoreFile, options)
            } else {
                BackupRestoreJob.start(
                    context,
                    Uri.fromFile(restoreFile),
                    sync = true,
                    options = options,
                )
            }

            // update the sync timestamp
            syncPreferences.lastSyncTimestamp().set(Date().time)
            onProgress(1f)
        } else {
            logcat(LogPriority.ERROR) { "Failed to write sync data to file" }
        }
    }

    private suspend fun createLocalBackup(options: BackupOptions): Backup {
        val cacheFile = File(context.cacheDir, LOCAL_BACKUP_FILE_NAME)
        // The backup creator writes into an existing file
        cacheFile.createNewFile()
        val uri = cacheFile.toUri()
        BackupCreator(context, false).backup(uri, options)
        return BackupDecoder(context).decode(uri)
    }

    private fun writeSyncDataToCache(backup: Backup): File? {
        val cacheFile = File(context.cacheDir, RESTORE_BACKUP_FILE_NAME)
        return try {
            cacheFile.outputStream().use { output ->
                output.write(protoBuf.encodeToByteArray(Backup.serializer(), backup))
            }
            cacheFile
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, throwable = e) { "Failed to write sync data to cache" }
            null
        }
    }

    /**
     * Finds the remote favorites that are new or changed on this device.
     */
    private suspend fun findChangedFavorites(backup: Backup): Pair<List<BackupManga>, List<BackupAnime>> {
        val manga = backup.backupManga.filter { it.favorite && isMangaDifferent(it) }
        val anime = backup.backupAnime.filter { it.favorite && isAnimeDifferent(it) }
        return Pair(manga, anime)
    }

    // FOX -->

    private suspend fun isMangaDifferent(remoteManga: BackupManga): Boolean {
        val localManga = getMangaByUrlAndSourceId.await(remoteManga.url, remoteManga.source) ?: return true
        return localManga.version != remoteManga.version ||
            localManga.favorite != remoteManga.favorite
    }

    private suspend fun isAnimeDifferent(remoteAnime: BackupAnime): Boolean {
        val localAnime = getAnimeByUrlAndSourceId.await(remoteAnime.url, remoteAnime.source) ?: return true
        return localAnime.version != remoteAnime.version ||
            localAnime.favorite != remoteAnime.favorite
    }

    companion object {
        private const val LOCAL_BACKUP_FILE_NAME = "foxikku_sync_local.proto.gz"
        private const val RESTORE_BACKUP_FILE_NAME = "foxikku_sync_data.proto"
    }
}

// FOX --> sync rules, internal so the unit tests can call them

internal fun List<BackupPreference>.withoutPrivate(privateSettings: Boolean): List<BackupPreference> {
    return if (privateSettings) this else filterNot { Preference.isPrivate(it.key) }
}

/**
 * Drops the parts of a remote entry that this device does not sync, so restoring it doesn't overwrite them with the
 * remote device's copy.
 */
internal fun BackupManga.dropPartsNotSynced(syncOptions: SyncSettings) {
    if (!syncOptions.chapters) chapters = emptyList()
    if (!syncOptions.tracking) tracking = emptyList()
    if (!syncOptions.history) history = emptyList()
}

internal fun BackupAnime.dropPartsNotSynced(syncOptions: SyncSettings) {
    if (!syncOptions.chapters) episodes = emptyList()
    if (!syncOptions.tracking) tracking = emptyList()
    if (!syncOptions.history) history = emptyList()
}

internal fun SyncSettings.toRestoreOptions() = RestoreOptions(
    libraryEntries = libraryEntries,
    categories = categories,
    appSettings = appSettings,
    extensionStores = extensionStores,
    customButtons = customButtons,
    sourceSettings = sourceSettings,
)

/**
 * Takes entries that the remote backup has as not in the library out of the local library. The remote side did
 * the removal, so it wins over an entry this device has as a favorite.
 */
internal suspend fun removeFromLocalLibrary(
    nonFavoriteManga: List<BackupManga>,
    nonFavoriteAnime: List<BackupAnime>,
    getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId,
    getAnimeByUrlAndSourceId: GetAnimeByUrlAndSourceId,
    mangaRepository: MangaRepository,
    animeRepository: AnimeRepository,
) {
    nonFavoriteManga.forEach { remote ->
        val local = getMangaByUrlAndSourceId.await(remote.url, remote.source) ?: return@forEach
        if (local.favorite) {
            mangaRepository.updateManga(MangaUpdate(id = local.id, favorite = false))
        }
    }
    nonFavoriteAnime.forEach { remote ->
        val local = getAnimeByUrlAndSourceId.await(remote.url, remote.source) ?: return@forEach
        if (local.favorite) {
            animeRepository.updateAnime(AnimeUpdate(id = local.id, favorite = false))
        }
    }
}
// FOX <--
