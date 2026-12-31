// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.domain.migration.usecase

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.hasCustomBackground
import eu.kanade.domain.entries.anime.model.hasCustomCover
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.domain.migration.model.MigrationFlag
import mihon.domain.migration.model.MigrationOutcome
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.toEpisodeUpdate
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import java.time.Instant

/**
 * Moves the data of one anime to the anime found on a new source.
 *
 * Returns false when the target source is missing, when the target source fails, or when a
 * write fails. The old entry stays in the library and its downloads stay on disk until the
 * target entry is ready.
 *
 * @param current the anime in the library.
 * @param target the anime on the new source. It does not have to be in the library.
 * @param replace true to replace [current] in the library, false to copy the data only.
 * @param presetFlags the data to move. When null, the saved migration settings are used.
 */
class MigrateAnimeUseCase(
    private val sourceManager: AnimeSourceManager,
    private val trackerManager: TrackerManager,
    private val downloadManager: AnimeDownloadManager,
    private val updateAnime: UpdateAnime,
    private val updateAnimeFromRemote: UpdateAnimeFromRemote,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val updateEpisode: UpdateEpisode,
    private val getCategories: GetAnimeCategories,
    private val setAnimeCategories: SetAnimeCategories,
    private val getTracks: GetAnimeTracks,
    private val insertTrack: InsertAnimeTrack,
    private val coverCache: AnimeCoverCache,
    private val backgroundCache: AnimeBackgroundCache,
    private val sourcePreferences: eu.kanade.domain.source.service.SourcePreferences,
) {
    private val enhancedServices by lazy { trackerManager.trackers.filterIsInstance<EnhancedAnimeTracker>() }

    suspend operator fun invoke(
        current: Anime,
        target: Anime,
        replace: Boolean,
        presetFlags: Set<MigrationFlag>? = null,
    ): Boolean = migrate(current, target, replace, presetFlags) is MigrationOutcome.Success

    /** Same as [invoke], but tells the caller why a migration failed. */
    suspend fun migrate(
        current: Anime,
        target: Anime,
        replace: Boolean,
        presetFlags: Set<MigrationFlag>? = null,
    ): MigrationOutcome {
        val targetSource = sourceManager.get(target.source)
            ?: return MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_NOT_INSTALLED)
        val currentSource = sourceManager.get(current.source)
        val flags = presetFlags
            ?: MigrationFlag.fromBit(sourcePreferences.migrationFlags().get())

        // Network work comes first. A failure or a cancel here writes nothing.
        try {
            updateAnimeFromRemote.awaitEpisodesUpdate(
                source = targetSource,
                anime = target,
                fetchEpisodes = true,
            ).getOrThrow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Could not fetch the episodes of the new source" }
            return MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_FETCH_FAILED, e)
        }

        // Read the data to copy before the commit, so a cancel during this step changes nothing.
        val prevEpisodes = if (MigrationFlag.EPISODES in flags) {
            getEpisodesByAnimeId.await(current.id)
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
                val updatedTrack = track.copy(animeId = target.id)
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
                // Copy the seen state, the bookmark and the fetch date of each matching episode
                if (MigrationFlag.EPISODES in flags) {
                    val episodes = getEpisodesByAnimeId.await(target.id)
                    val maxEpisodeSeen = prevEpisodes
                        .filter { it.seen }
                        .maxOfOrNull { it.episodeNumber }

                    val updatedEpisodes = episodes.map { episode ->
                        var updatedEpisode = episode
                        if (updatedEpisode.isRecognizedNumber) {
                            val prevEpisode = prevEpisodes
                                .find { it.isRecognizedNumber && it.episodeNumber == updatedEpisode.episodeNumber }

                            if (prevEpisode != null) {
                                updatedEpisode = updatedEpisode.copy(
                                    seen = prevEpisode.seen,
                                    dateFetch = prevEpisode.dateFetch,
                                    bookmark = prevEpisode.bookmark,
                                )
                            } else if (maxEpisodeSeen != null && updatedEpisode.episodeNumber <= maxEpisodeSeen) {
                                // Episodes that only exist on the new source stay seen up to the last seen number
                                updatedEpisode = updatedEpisode.copy(seen = true)
                            }
                        }
                        updatedEpisode
                    }

                    updateEpisode.awaitAll(updatedEpisodes.map { it.toEpisodeUpdate() })
                }

                if (MigrationFlag.CATEGORY in flags) {
                    setAnimeCategories.await(target.id, categoryIds)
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

                if (MigrationFlag.CUSTOM_BACKGROUND in flags && current.hasCustomBackground()) {
                    try {
                        backgroundCache.getCustomBackgroundFile(current.id).inputStream().use { stream ->
                            backgroundCache.setCustomBackgroundToCache(target, stream)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Could not copy the custom background" }
                    }
                }

                // Add the target to the library before removing the old entry or its downloads.
                updateAnime.await(
                    AnimeUpdate(
                        id = target.id,
                        favorite = true,
                        episodeFlags = current.episodeFlags.takeIf { MigrationFlag.EXTRA in flags },
                        viewerFlags = current.viewerFlags.takeIf { MigrationFlag.EXTRA in flags },
                        dateAdded = if (replace) current.dateAdded else Instant.now().toEpochMilli(),
                    ),
                )

                // Delete the downloads of the old anime only after the target is in the library.
                if (MigrationFlag.REMOVE_DOWNLOAD in flags && currentSource != null) {
                    try {
                        downloadManager.deleteAnime(current, currentSource)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Could not delete the old downloads" }
                    }
                }

                // Remove the old entry last, so a failure above never loses it.
                if (replace) {
                    updateAnime.awaitUpdateFavorite(current.id, favorite = false)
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
