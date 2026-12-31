package eu.kanade.tachiyomi.data.track.kitsu.dto

import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.kitsu.Kitsu
import eu.kanade.tachiyomi.data.track.kitsu.KitsuApi
import eu.kanade.tachiyomi.data.track.kitsu.KitsuDateHelper
import eu.kanade.tachiyomi.data.track.model.AnimeTrackSearch
import eu.kanade.tachiyomi.data.track.model.MangaTrackSearch
import eu.kanade.tachiyomi.data.track.unknownTrackerStatus
import kotlinx.serialization.Serializable

@Serializable
data class KitsuListSearchResult(
    val data: List<KitsuListSearchItemData>,
    val included: List<KitsuListSearchItemIncluded> = emptyList(),
) {
    fun firstToMangaTrack(): MangaTrackSearch {
        require(data.isNotEmpty()) { "Missing User data from Kitsu" }
        require(included.isNotEmpty()) { "Missing Manga data from Kitsu" }

        val userData = data[0]
        val userDataAttrs = userData.attributes
        val manga = included[0]

        return MangaTrackSearch.create(TrackerManager.KITSU).apply {
            remote_id = userData.id
            title = manga.attributes.canonicalTitle
            total_chapters = manga.attributes.chapterCount ?: 0
            cover_url = manga.attributes.posterImage?.original ?: ""
            summary = manga.attributes.synopsis ?: ""
            // FOX --> the Kitsu link uses the media id, not the library entry id (Ranger round 8 L3)
            tracking_url = KitsuApi.mangaUrl(manga.id)
            // FOX <--
            publishing_status = manga.attributes.status
            publishing_type = manga.attributes.mangaType ?: ""
            start_date = userDataAttrs.startedAt ?: ""
            started_reading_date = KitsuDateHelper.parse(userDataAttrs.startedAt)
            finished_reading_date = KitsuDateHelper.parse(userDataAttrs.finishedAt)
            // FOX --> unknown status falls back to planned instead of throwing (Ranger round 8 L2)
            status = when (userDataAttrs.status) {
                "current" -> Kitsu.READING
                "completed" -> Kitsu.COMPLETED
                "on_hold" -> Kitsu.ON_HOLD
                "dropped" -> Kitsu.DROPPED
                "planned" -> Kitsu.PLAN_TO_READ
                else -> unknownTrackerStatus(userDataAttrs.status, Kitsu.PLAN_TO_READ)
            }
            score = userDataAttrs.ratingTwenty?.let { it / 2.0 } ?: 0.0
            last_chapter_read = userDataAttrs.progress.toDouble()
            private = userDataAttrs.private
        }
    }

    fun firstToAnimeTrack(): AnimeTrackSearch {
        require(data.isNotEmpty()) { "Missing User data from Kitsu" }
        require(included.isNotEmpty()) { "Missing Manga data from Kitsu" }

        val userData = data[0]
        val userDataAttrs = userData.attributes
        val anime = included[0]

        return AnimeTrackSearch.create(TrackerManager.KITSU).apply {
            remote_id = userData.id
            title = anime.attributes.canonicalTitle
            total_episodes = anime.attributes.episodeCount ?: 0
            cover_url = anime.attributes.posterImage?.original ?: ""
            summary = anime.attributes.synopsis ?: ""
            // FOX --> the Kitsu link uses the media id, not the library entry id (Ranger round 8 L3)
            tracking_url = KitsuApi.animeUrl(anime.id)
            // FOX <--
            publishing_status = anime.attributes.status
            publishing_type = anime.attributes.showType ?: ""
            start_date = userDataAttrs.startedAt ?: ""
            started_watching_date = KitsuDateHelper.parse(userDataAttrs.startedAt)
            finished_watching_date = KitsuDateHelper.parse(userDataAttrs.finishedAt)
            // FOX --> unknown status falls back to planned instead of throwing (Ranger round 8 L2)
            status = when (userDataAttrs.status) {
                "current" -> Kitsu.WATCHING
                "completed" -> Kitsu.COMPLETED
                "on_hold" -> Kitsu.ON_HOLD
                "dropped" -> Kitsu.DROPPED
                "planned" -> Kitsu.PLAN_TO_WATCH
                else -> unknownTrackerStatus(userDataAttrs.status, Kitsu.PLAN_TO_WATCH)
            }
            score = userDataAttrs.ratingTwenty?.let { it / 2.0 } ?: 0.0
            last_episode_seen = userDataAttrs.progress.toDouble()
            private = userDataAttrs.private
        }
    }
}

@Serializable
data class KitsuListSearchItemData(
    val id: Long,
    val attributes: KitsuListSearchItemDataAttributes,
)

@Serializable
data class KitsuListSearchItemDataAttributes(
    val status: String,
    val startedAt: String?,
    val finishedAt: String?,
    val ratingTwenty: Int?,
    val progress: Int,
    val private: Boolean,
)

@Serializable
data class KitsuListSearchItemIncluded(
    val id: Long,
    val attributes: KitsuListSearchItemIncludedAttributes,
)

@Serializable
data class KitsuListSearchItemIncludedAttributes(
    val canonicalTitle: String,
    val chapterCount: Long?,
    val episodeCount: Long?,
    val mangaType: String?,
    val showType: String?,
    val posterImage: KitsuSearchItemCover?,
    val synopsis: String?,
    val startDate: String?,
    val status: String,
)
