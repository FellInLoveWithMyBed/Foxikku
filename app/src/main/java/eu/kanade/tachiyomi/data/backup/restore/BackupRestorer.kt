package eu.kanade.tachiyomi.data.backup.restore

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.CustomButtonRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionsRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.FeedRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaExtensionRepoRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.SavedSearchRestorer
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.custom_button_settings
import tachiyomi.i18n.app_settings
import tachiyomi.i18n.categories
import tachiyomi.i18n.extensionRepo_settings
import tachiyomi.i18n.extensionStores
import tachiyomi.i18n.label_library
import tachiyomi.i18n.source_settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupRestorer(
    private val context: Context,
    private val notifier: BackupNotifier,
    private val isSync: Boolean,

    private val animeCategoriesRestorer: AnimeCategoriesRestorer = AnimeCategoriesRestorer(),
    private val mangaCategoriesRestorer: MangaCategoriesRestorer = MangaCategoriesRestorer(),
    private val preferenceRestorer: PreferenceRestorer = PreferenceRestorer(context),
    private val animeExtensionStoreRestorer: AnimeExtensionStoreRestorer = AnimeExtensionStoreRestorer(),
    private val mangaExtensionRepoRestorer: MangaExtensionRepoRestorer = MangaExtensionRepoRestorer(),
    private val customButtonRestorer: CustomButtonRestorer = CustomButtonRestorer(),
    private val animeRestorer: AnimeRestorer = AnimeRestorer(),
    private val mangaRestorer: MangaRestorer = MangaRestorer(),
    private val extensionsRestorer: ExtensionsRestorer = ExtensionsRestorer(context),
    private val savedSearchRestorer: SavedSearchRestorer = SavedSearchRestorer(),
    private val feedRestorer: FeedRestorer = FeedRestorer(),
    // FOX --> seam for the JVM unit tests; the default is the app behavior
    private val backupDecoder: BackupDecoder = BackupDecoder(context),
    // FOX <--
) {

    private var restoreAmount = 0
    private var restoreProgress = 0
    private val errors = mutableListOf<Pair<Date, String>>()

    /**
     * Mapping of source ID to source name from backup data
     */
    private var animeSourceMapping: Map<Long, String> = emptyMap()
    private var mangaSourceMapping: Map<Long, String> = emptyMap()

    suspend fun restore(uri: Uri, options: RestoreOptions) {
        val startTime = System.currentTimeMillis()

        restoreFromFile(uri, options)

        val time = System.currentTimeMillis() - startTime

        val logFile = writeErrorLog()

        notifier.showRestoreComplete(
            time,
            errorCount(),
            logFile.parent,
            logFile.name,
            isSync,
        )
    }

    private suspend fun restoreFromFile(uri: Uri, options: RestoreOptions) {
        val backup = backupDecoder.decode(uri)

        // Store source mapping for error messages
        val backupAnimeMaps = backup.backupAnimeSources
        animeSourceMapping = backupAnimeMaps.associate { it.sourceId to it.name }
        val backupMangaMaps = backup.backupSources
        mangaSourceMapping = backupMangaMaps.associate { it.sourceId to it.name }

        if (options.libraryEntries) {
            restoreAmount += backup.backupManga.size + backup.backupAnime.size + 1
        }
        if (options.categories) {
            restoreAmount += 2 // +2 for anime and manga categories
        }
        if (options.appSettings) {
            restoreAmount += 1
        }
        if (options.extensionStores) {
            restoreAmount += backup.backupAnimeExtensionStores.size + backup.backupMangaExtensionRepo.size
        }
        if (options.customButtons) {
            restoreAmount += 1
        }
        if (options.sourceSettings) {
            restoreAmount += 1
        }
        if (options.extensions) {
            restoreAmount += 1
        }

        coroutineScope {
            val categoriesJob = if (options.categories) {
                restoreCategories(
                    backupAnimeCategories = backup.backupAnimeCategories,
                    backupMangaCategories = backup.backupCategories,
                )
            } else {
                null
            }
            if (options.appSettings) {
                restoreAppPreferences(backup.backupPreferences, backup.backupCategories.takeIf { options.categories })
            }
            if (options.sourceSettings) {
                restoreSourcePreferences(backup.backupSourcePreferences)
            }
            if (options.libraryEntries) {
                // Entries need the restored category rows to attach their categories.
                categoriesJob?.join()
                restoreAnime(backup.backupAnime, if (options.categories) backup.backupAnimeCategories else emptyList())
                restoreManga(backup.backupManga, if (options.categories) backup.backupCategories else emptyList())
                restoreSavedSearchesAndFeeds(backup.backupSavedSearches, backup.backupFeeds)
            }
            if (options.extensionStores) {
                restoreExtensionStores(backup.backupAnimeExtensionStores, backup.backupMangaExtensionRepo)
            }
            if (options.customButtons) {
                restoreCustomButtons(backup.backupCustomButton)
            }
            if (options.extensions) {
                restoreExtensions(backup.backupExtensions)
            }

            // TODO: optionally trigger online library + tracker update
        }
    }

    private fun CoroutineScope.restoreCategories(
        backupAnimeCategories: List<BackupCategory>,
        backupMangaCategories: List<BackupCategory>,
    ) = launchSection(context.stringResource(MR.strings.categories)) {
        try {
            animeCategoriesRestorer(backupAnimeCategories)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordError("Anime categories: ${e.message}")
        }
        try {
            mangaCategoriesRestorer(backupMangaCategories)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordError("Manga categories: ${e.message}")
        }

        restoreProgress += 1
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.categories),
            restoreProgress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreAnime(
        backupAnimes: List<BackupAnime>,
        backupAnimeCategories: List<BackupCategory>,
    ) = launch {
        animeRestorer.sortByNew(backupAnimes)
            .forEach {
                ensureActive()

                val seasons = it.id?.let { id -> backupAnimes.filter { s -> s.parentId == id } }.orEmpty()
                try {
                    animeRestorer.restore(it, backupAnimeCategories, seasons)
                } catch (e: Exception) {
                    val sourceName = animeSourceMapping[it.source] ?: it.source.toString()
                    recordError("${it.title} [$sourceName]: ${e.message}")
                }

                restoreProgress += 1
                notifier.showRestoreProgress(it.title, restoreProgress, restoreAmount, isSync)
            }
    }

    private fun CoroutineScope.restoreManga(
        backupMangas: List<BackupManga>,
        backupMangaCategories: List<BackupCategory>,
    ) = launch {
        mangaRestorer.sortByNew(backupMangas)
            .forEach {
                ensureActive()

                try {
                    mangaRestorer.restore(it, backupMangaCategories)
                } catch (e: Exception) {
                    val sourceName = mangaSourceMapping[it.source] ?: it.source.toString()
                    recordError("${it.title} [$sourceName]: ${e.message}")
                }

                restoreProgress += 1
                notifier.showRestoreProgress(it.title, restoreProgress, restoreAmount, isSync)
            }
    }

    private fun CoroutineScope.restoreSavedSearchesAndFeeds(
        backupSavedSearches: List<BackupSavedSearch>,
        backupFeeds: List<BackupFeed>,
    ) = launchSection(context.stringResource(MR.strings.label_library)) {
        try {
            savedSearchRestorer.restoreSavedSearches(backupSavedSearches)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordError("Saved searches: ${e.message}")
        }
        try {
            feedRestorer.restoreFeeds(backupFeeds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordError("Feeds: ${e.message}")
        }

        restoreProgress += 1
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.label_library),
            restoreProgress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreAppPreferences(
        preferences: List<BackupPreference>,
        categories: List<BackupCategory>?,
    ) = launchSection(context.stringResource(MR.strings.app_settings)) {
        preferenceRestorer.restoreApp(
            preferences,
            categories,
        )

        restoreProgress += 1
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.app_settings),
            restoreProgress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreSourcePreferences(preferences: List<BackupSourcePreferences>) =
        launchSection(context.stringResource(MR.strings.source_settings)) {
            preferenceRestorer.restoreSource(preferences)

            restoreProgress += 1
            notifier.showRestoreProgress(
                context.stringResource(MR.strings.source_settings),
                restoreProgress,
                restoreAmount,
                isSync,
            )
        }

    private fun CoroutineScope.restoreExtensionStores(
        backupAnimeExtensionStores: List<BackupExtensionStore>,
        backupMangaExtensionRepo: List<BackupExtensionRepos>,
    ) = launchSection(context.stringResource(MR.strings.extensionStores)) {
        backupAnimeExtensionStores
            .forEach {
                ensureActive()

                try {
                    animeExtensionStoreRestorer(it)
                } catch (e: Exception) {
                    recordError("Error Adding Anime Repo: ${it.name} : ${e.message}")
                }

                restoreProgress += 1
                notifier.showRestoreProgress(
                    context.stringResource(MR.strings.extensionStores),
                    restoreProgress,
                    restoreAmount,
                    isSync,
                )
            }

        // FOX --> drop a seeded default store that the restored backup does not have
        try {
            animeExtensionStoreRestorer.removeDefaultStoresMissingFrom(
                backupAnimeExtensionStores.map { it.indexUrl },
            )
        } catch (e: Exception) {
            recordError("Error Removing Default Anime Repo: ${e.message}")
        }
        // FOX <--

        backupMangaExtensionRepo
            .forEach {
                ensureActive()

                try {
                    mangaExtensionRepoRestorer(it)
                } catch (e: Exception) {
                    recordError("Error Adding Manga Repo: ${it.name} : ${e.message}")
                }

                restoreProgress += 1
                notifier.showRestoreProgress(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    restoreProgress,
                    restoreAmount,
                    isSync,
                )
            }

        // FOX --> drop a seeded default repo that the restored backup does not have
        try {
            mangaExtensionRepoRestorer.removeDefaultReposMissingFrom(
                backupMangaExtensionRepo.map { it.baseUrl },
            )
        } catch (e: Exception) {
            recordError("Error Removing Default Manga Repo: ${e.message}")
        }
        // FOX <--
    }

    private fun CoroutineScope.restoreCustomButtons(customButtons: List<BackupCustomButtons>) =
        launchSection(context.stringResource(AYMR.strings.custom_button_settings)) {
            customButtonRestorer(customButtons)

            restoreProgress += 1
            notifier.showRestoreProgress(
                context.stringResource(AYMR.strings.custom_button_settings),
                restoreProgress,
                restoreAmount,
                isSync,
            )
        }

    private fun CoroutineScope.restoreExtensions(extensions: List<BackupExtension>) =
        launchSection(context.stringResource(MR.strings.source_settings)) {
            extensionsRestorer.restoreExtensions(extensions)

            restoreProgress += 1
            notifier.showRestoreProgress(
                context.stringResource(MR.strings.source_settings),
                restoreProgress,
                restoreAmount,
                isSync,
            )
        }

    /**
     * Runs one restore section in isolation. A failure is recorded in the error log and does not
     * cancel or skip the other sections of a partially valid backup.
     */
    private fun CoroutineScope.launchSection(label: String, block: suspend () -> Unit) = launch {
        ensureActive()
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordError("$label: ${e.message}")
        }
    }

    private fun recordError(message: String) {
        synchronized(errors) {
            errors.add(Date() to message)
        }
    }

    private fun errorCount(): Int = synchronized(errors) { errors.size }

    private fun writeErrorLog(): File {
        try {
            val snapshot = synchronized(errors) { errors.toList() }
            if (snapshot.isNotEmpty()) {
                val file = context.createFileInCacheDir("aniyomi_restore_error.txt")
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

                file.bufferedWriter().use { out ->
                    snapshot.forEach { (date, message) ->
                        out.write("[${sdf.format(date)}] $message\n")
                    }
                }
                return file
            }
        } catch (e: Exception) {
            // Empty
        }
        return File("")
    }
}
