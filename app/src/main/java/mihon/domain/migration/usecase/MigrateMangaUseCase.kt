// FOX --> ported from komikku-app/komikku, mass migration. Adapted for manga.
package mihon.domain.migration.usecase

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.MangaUpdateMutex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.domain.migration.model.MigrationFlag
import mihon.domain.migration.model.MigrationOutcome
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.toChapterUpdate
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import java.time.Instant

/**
 * Moves the data of one manga to the manga found on a new source.
 *
 * Returns false when the target source is missing, when the target source fails, or when a
 * write fails. The old entry stays in the library and its downloads stay on disk until the
 * target entry is ready.
 *
 * @param current the manga in the library.
 * @param target the manga on the new source. It does not have to be in the library.
 * @param replace true to replace [current] in the library, false to copy the data only.
 * @param presetFlags the data to move. When null, the saved migration settings are used.
 */
class MigrateMangaUseCase(
    private val sourceManager: MangaSourceManager,
    private val trackerManager: TrackerManager,
    private val downloadManager: MangaDownloadManager,
    private val updateManga: UpdateManga,
    private val syncChaptersWithSource: SyncChaptersWithSource,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val updateChapter: UpdateChapter,
    private val getCategories: GetMangaCategories,
    private val setMangaCategories: SetMangaCategories,
    private val getTracks: GetMangaTracks,
    private val insertTrack: InsertMangaTrack,
    private val coverCache: MangaCoverCache,
    private val sourcePreferences: SourcePreferences,
) {
    private val enhancedServices by lazy { trackerManager.trackers.filterIsInstance<EnhancedMangaTracker>() }

    suspend operator fun invoke(
        current: Manga,
        target: Manga,
        replace: Boolean,
        presetFlags: Set<MigrationFlag>? = null,
    ): Boolean = migrate(current, target, replace, presetFlags) is MigrationOutcome.Success

    /** Same as [invoke], but tells the caller why a migration failed. */
    suspend fun migrate(
        current: Manga,
        target: Manga,
        replace: Boolean,
        presetFlags: Set<MigrationFlag>? = null,
    ): MigrationOutcome {
        val targetSource = sourceManager.get(target.source)
            ?: return MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_NOT_INSTALLED)
        val currentSource = sourceManager.get(current.source)
        val flags = presetFlags
            ?: MigrationFlag.fromBit(sourcePreferences.mangaMigrationFlags().get())

        // Network work comes first. A failure or a cancel here writes nothing.
        val fetchedChapters = try {
            val knownChapters = getChaptersByMangaId.await(target.id).map { it.toSChapter() }
            val update = MangaUpdateMutex.withLock(target.id) {
                targetSource.getMangaUpdate(
                    manga = target.toSManga(),
                    chapters = knownChapters,
                    fetchDetails = true,
                    fetchChapters = true,
                )
            }
            update.chapters
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Could not fetch the chapters of the new source" }
            return MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_FETCH_FAILED, e)
        }

        // Read the data to copy before the commit, so a cancel during this step changes nothing.
        val prevChapters = if (MigrationFlag.EPISODES in flags) {
            getChaptersByMangaId.await(current.id)
        } else {
            emptyList()
        }
        val categoryIds = if (MigrationFlag.CATEGORY in flags) {
            getCategories.await(current.id).map { it.id }
        } else {
            emptyList()
        }
        val migratedTracks = if (MigrationFlag.TRACK in flags) {
            getTracks.await(current.id).mapNotNull { track ->
                val updatedTrack = track.copy(mangaId = target.id)
                val service = enhancedServices.firstOrNull {
                    it.isTrackFrom(updatedTrack, current, currentSource)
                }
                if (service != null) {
                    service.migrateTrack(updatedTrack, target, targetSource)
                } else {
                    updatedTrack
                }
            }
        } else {
            emptyList()
        }

        return try {
            withContext(NonCancellable) {
                syncChaptersWithSource.await(fetchedChapters, target, targetSource, manualFetch = true)

                // Copy the read state, the bookmark, the last page and the fetch date of each matching chapter
                if (MigrationFlag.EPISODES in flags) {
                    val chapters = getChaptersByMangaId.await(target.id)
                    val maxChapterRead = prevChapters
                        .filter { it.read }
                        .maxOfOrNull { it.chapterNumber }

                    val updatedChapters = chapters.map { chapter ->
                        var updatedChapter = chapter
                        if (updatedChapter.isRecognizedNumber) {
                            val prevChapter = prevChapters
                                .find { it.isRecognizedNumber && it.chapterNumber == updatedChapter.chapterNumber }

                            if (prevChapter != null) {
                                updatedChapter = updatedChapter.copy(
                                    read = prevChapter.read,
                                    dateFetch = prevChapter.dateFetch,
                                    bookmark = prevChapter.bookmark,
                                    lastPageRead = prevChapter.lastPageRead,
                                )
                            } else if (maxChapterRead != null && updatedChapter.chapterNumber <= maxChapterRead) {
                                // Chapters that only exist on the new source stay read up to the last read number
                                updatedChapter = updatedChapter.copy(read = true)
                            }
                        }
                        updatedChapter
                    }

                    updateChapter.awaitAll(updatedChapters.map { it.toChapterUpdate() })
                }

                if (MigrationFlag.CATEGORY in flags) {
                    setMangaCategories.await(target.id, categoryIds)
                }

                if (MigrationFlag.TRACK in flags && migratedTracks.isNotEmpty()) {
                    insertTrack.awaitAll(migratedTracks)
                }

                if (MigrationFlag.CUSTOM_COVER in flags && current.hasCustomCover()) {
                    try {
                        coverCache.getCustomCoverFile(current.id).inputStream().use { stream ->
                            coverCache.setCustomCoverToCache(target, stream)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Could not copy the custom cover" }
                    }
                }

                // Add the target to the library before removing the old entry or its downloads.
                updateManga.await(
                    MangaUpdate(
                        id = target.id,
                        favorite = true,
                        chapterFlags = current.chapterFlags.takeIf { MigrationFlag.EXTRA in flags },
                        viewerFlags = current.viewerFlags.takeIf { MigrationFlag.EXTRA in flags },
                        dateAdded = if (replace) current.dateAdded else Instant.now().toEpochMilli(),
                    ),
                )

                // Delete the downloads of the old manga only after the target is in the library.
                if (MigrationFlag.REMOVE_DOWNLOAD in flags && currentSource != null) {
                    try {
                        downloadManager.deleteManga(current, currentSource)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Could not delete the old downloads" }
                    }
                }

                // Remove the old entry last, so a failure above never loses it.
                if (replace) {
                    updateManga.awaitUpdateFavorite(current.id, favorite = false)
                }
            }
            MigrationOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e)
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.WRITE_FAILED, e)
        }
    }
}
// FOX <--
