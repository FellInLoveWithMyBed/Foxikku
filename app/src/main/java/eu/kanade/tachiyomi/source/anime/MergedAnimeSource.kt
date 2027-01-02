package eu.kanade.tachiyomi.source.anime

import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.domain.items.episode.model.toSEpisode
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import exh.source.MERGED_SOURCE_ID
import logcat.LogPriority
import mihon.domain.items.episode.interactor.FilterEpisodesForDownload
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetMergedAnimeReferencesById
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.injectLazy

// FOX --> merged entries, ported from Anikku/Komikku (MergedSource)
class MergedAnimeSource : AnimeHttpSource() {
    private val getAnime: GetAnime by injectLazy()
    private val getMergedAnimeReferencesById: GetMergedAnimeReferencesById by injectLazy()
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId by injectLazy()
    private val syncEpisodesWithSource: SyncEpisodesWithSource by injectLazy()
    private val filterEpisodesForDownload: FilterEpisodesForDownload by injectLazy()
    private val sourceManager: AnimeSourceManager by injectLazy()
    private val downloadManager: AnimeDownloadManager by injectLazy()

    override val id: Long = MERGED_SOURCE_ID

    override val baseUrl = ""

    override val lang = "all"

    override val name = "MergedSource"

    override val supportsLatest = false

    override suspend fun getAnimeDetails(anime: SAnime): SAnime {
        val mergedAnime = getAnime.await(anime.url, id) ?: return anime
        val references = getMergedAnimeReferencesById.await(mergedAnime.id)
        val infoReference = references.firstOrNull { it.isInfoAnime }
            ?: references.firstOrNull { it.animeId != null && it.animeId != it.mergeId }
        val infoAnime = infoReference
            ?.takeIf { it.animeId != mergedAnime.id }
            ?.let { getAnime.await(it.animeUrl, it.animeSourceId) }
        return (infoAnime ?: mergedAnime).toSAnime().also {
            it.url = anime.url
            it.thumbnail_url = infoAnime?.thumbnailUrl ?: mergedAnime.thumbnailUrl
            it.background_url = infoAnime?.backgroundUrl ?: mergedAnime.backgroundUrl
        }
    }

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = throw UnsupportedOperationException()

    /**
     * Fetches episode updates for every entry in the merge, syncs them to their own entry and
     * queues downloads for the entries that have downloads enabled.
     */
    suspend fun fetchEpisodesAndSync(anime: Anime, fetchWindow: Pair<Long, Long>): MergedAnimeUpdateResult {
        val references = getMergedAnimeReferencesById.await(anime.id)
        if (references.isEmpty()) {
            throw IllegalStateException("Merged anime has no references")
        }
        var hasDownloads = false
        val newEpisodes = mutableListOf<Episode>()
        for (reference in references) {
            if (reference.animeSourceId == MERGED_SOURCE_ID || !reference.getEpisodeUpdates) continue
            val animeId = reference.animeId ?: continue
            try {
                val childAnime = getAnime.await(animeId) ?: continue
                val source = sourceManager.getOrStub(childAnime.source)
                val knownEpisodes = getEpisodesByAnimeId.await(childAnime.id).map { it.toSEpisode() }
                val update = source.getAnimeEpisodeUpdate(
                    anime = childAnime.toSAnime(),
                    episodes = knownEpisodes,
                    fetchDetails = false,
                    fetchEpisodes = true,
                )
                val syncedEpisodes = syncEpisodesWithSource.await(
                    rawSourceEpisodes = update.episodes,
                    anime = childAnime,
                    source = source,
                    manualFetch = false,
                    fetchWindow = fetchWindow,
                )
                if (reference.downloadEpisodes && syncedEpisodes.isNotEmpty()) {
                    val episodesToDownload = filterEpisodesForDownload.await(childAnime, syncedEpisodes)
                    if (episodesToDownload.isNotEmpty()) {
                        downloadManager.downloadEpisodes(childAnime, episodesToDownload, autoStart = false)
                        hasDownloads = true
                    }
                }
                newEpisodes.addAll(syncedEpisodes)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to update merged anime $animeId of ${anime.id}" }
            }
        }
        return MergedAnimeUpdateResult(newEpisodes, hasDownloads)
    }
}

data class MergedAnimeUpdateResult(
    val newEpisodes: List<Episode>,
    val hasDownloads: Boolean,
)
// FOX <--
