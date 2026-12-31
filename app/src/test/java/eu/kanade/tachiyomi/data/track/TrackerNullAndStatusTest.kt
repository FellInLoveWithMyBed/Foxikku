package eu.kanade.tachiyomi.data.track

import eu.kanade.tachiyomi.data.database.models.anime.AnimeTrack
import eu.kanade.tachiyomi.data.database.models.manga.MangaTrack
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.anilist.dto.ALAnime
import eu.kanade.tachiyomi.data.track.anilist.dto.ALFuzzyDate
import eu.kanade.tachiyomi.data.track.anilist.dto.ALManga
import eu.kanade.tachiyomi.data.track.anilist.dto.ALSearchItem
import eu.kanade.tachiyomi.data.track.anilist.dto.ALStaff
import eu.kanade.tachiyomi.data.track.anilist.dto.ALStudios
import eu.kanade.tachiyomi.data.track.anilist.dto.ALUserAnime
import eu.kanade.tachiyomi.data.track.anilist.dto.ALUserManga
import eu.kanade.tachiyomi.data.track.bangumi.Bangumi
import eu.kanade.tachiyomi.data.track.bangumi.dto.BGMCollectionResponse
import eu.kanade.tachiyomi.data.track.kitsu.Kitsu
import eu.kanade.tachiyomi.data.track.kitsu.dto.KitsuListSearchResult
import eu.kanade.tachiyomi.data.track.mangaupdates.dto.MURecord
import eu.kanade.tachiyomi.data.track.mangaupdates.dto.toTrackSearch
import eu.kanade.tachiyomi.data.track.shikimori.dto.SMEntry
import eu.kanade.tachiyomi.data.track.shikimori.dto.SMUserListEntry
import eu.kanade.tachiyomi.data.track.simkl.Simkl
import eu.kanade.tachiyomi.data.track.simkl.dto.SimklSearchResult
import eu.kanade.tachiyomi.data.track.simkl.dto.SimklSyncItem
import eu.kanade.tachiyomi.data.track.simkl.dto.SimklSyncResult
import eu.kanade.tachiyomi.data.track.simkl.toSimklStatus
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import eu.kanade.tachiyomi.data.track.anilist.toApiStatus as toAnilistApiStatus
import eu.kanade.tachiyomi.data.track.kitsu.toApiStatus as toKitsuApiStatus

/**
 * Ranger round 7 M2/L3/L4 and round 8 L2/L3/L4: null DTO fields, unknown status values and the
 * Kitsu library link must not crash or point to the wrong entry.
 */
class TrackerNullAndStatusTest {

    private val json = Json { ignoreUnknownKeys = true }

    // region Shikimori null lists

    @Test
    fun `shikimori search result with null chapters and episodes maps to zero`() {
        val entry = json.decodeFromString<SMEntry>(
            """{"id":1,"name":"Ongoing","chapters":null,"episodes":null,"image":{"preview":"/p.jpg"},""" +
                """"score":7.5,"url":"/manga/1","status":"ongoing","kind":"manga","aired_on":null}""",
        )

        entry.toMangaTrack(1L).total_chapters shouldBe 0L
        entry.toAnimeTrack(1L).total_episodes shouldBe 0L
    }

    @Test
    fun `shikimori user list entry with null chapters and episodes maps to zero`() {
        val entry = json.decodeFromString<SMEntry>(
            """{"id":1,"name":"Ongoing","chapters":null,"episodes":null,"image":{"preview":"/p.jpg"},""" +
                """"score":7.5,"url":"/manga/1","status":"ongoing","kind":"manga","aired_on":null}""",
        )
        val listEntry = json.decodeFromString<SMUserListEntry>(
            """{"id":9,"chapters":null,"episodes":null,"score":8,"status":"watching"}""",
        )

        val manga = listEntry.toMangaTrack(1L, entry)
        manga.total_chapters shouldBe 0L
        manga.last_chapter_read shouldBe 0.0

        val anime = listEntry.toAnimeTrack(1L, entry)
        anime.total_episodes shouldBe 0L
        anime.last_episode_seen shouldBe 0.0
    }

    // endregion

    // region AniList null fields

    @Test
    fun `anilist fuzzy date accepts year only and null year`() {
        val yearOnly = ALFuzzyDate(year = 2020, month = null, day = null)
        val expected = LocalDate.of(2020, 1, 1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        yearOnly.toEpochMilli() shouldBe expected
        ALFuzzyDate(year = null, month = null, day = null).toEpochMilli() shouldBe 0L
    }

    @Test
    fun `anilist search item without staff or studios does not crash`() {
        val item = json.decodeFromString<ALSearchItem>(
            """{"id":1,"title":{"userPreferred":"Title"},"coverImage":{"large":"cover.jpg"},""" +
                """"description":null,"format":null,"status":null,""" +
                """"startDate":{"year":2020,"month":null,"day":null},""" +
                """"chapters":null,"episodes":null,"averageScore":null,"staff":null,"studios":null}""",
        )

        val manga = item.toALManga()
        manga.staff.edges.shouldBeEmpty()
        manga.startDateFuzzy shouldBe ALFuzzyDate(2020, null, null).toEpochMilli()

        val anime = item.toALAnime()
        anime.studios.edges.shouldBeEmpty()
    }

    // endregion

    // region Simkl null fields

    @Test
    fun `simkl search result without a title maps to empty title`() {
        val result = json.decodeFromString<SimklSearchResult>(
            """{"ids":{"simkl_id":7},"title_romaji":null,"title":null,"ep_count":null,"poster":null,""" +
                """"all_titles":null,"url":"https://simkl.com/7","status":null,"type":null,"year":null}""",
        )

        result.toTrackSearch("anime").title shouldBe ""
    }

    @Test
    fun `simkl sync item with null media or counts does not crash`() {
        val empty = json.decodeFromString<SimklSyncItem>(
            """{"show":null,"movie":null,"total_episodes_count":null,""" +
                """"watched_episodes_count":null,"user_rating":null}""",
        )
        empty.getFromType("show").shouldBeNull()
        empty.toAnimeTrack("show", "tv", "watching").shouldBeNull()

        val counts = json.decodeFromString<SimklSyncItem>(
            """{"show":{"title":"Show","ids":{"simkl":5}},"movie":null,""" +
                """"total_episodes_count":null,"watched_episodes_count":null,"user_rating":null}""",
        )
        val track = counts.toAnimeTrack("show", "tv", "watching")!!
        track.total_episodes shouldBe 0L
        track.last_episode_seen shouldBe 0.0
        track.status shouldBe Simkl.WATCHING
    }

    @Test
    fun `simkl sync result with missing sections returns null`() {
        val result = json.decodeFromString<SimklSyncResult>(
            """{"anime":null,"tv":null,"movies":null}""",
        )

        result.getFromType("anime").shouldBeNull()
        result.getFromType("movies").shouldBeNull()
    }

    // endregion

    // region status mapping

    @Test
    fun `unknown or null bangumi collection type falls back to plan to read`() {
        BGMCollectionResponse(rate = null, type = null).getStatus() shouldBe Bangumi.PLAN_TO_READ
        BGMCollectionResponse(rate = null, type = 99).getStatus() shouldBe Bangumi.PLAN_TO_READ
        BGMCollectionResponse(rate = null, type = 3).getStatus() shouldBe Bangumi.READING
    }

    @Test
    fun `unknown anilist and kitsu list status falls back instead of throwing`() {
        val alManga = ALManga(
            remoteId = 1L,
            title = "Manga",
            imageUrl = "",
            description = null,
            format = "",
            publishingStatus = "",
            startDateFuzzy = 0L,
            totalChapters = 0L,
            averageScore = 0,
            staff = ALStaff(emptyList()),
        )
        val userManga = ALUserManga(
            libraryId = 1L,
            listStatus = "SURPRISE",
            scoreRaw = 0,
            chaptersRead = 0,
            startDateFuzzy = 0L,
            completedDateFuzzy = 0L,
            manga = alManga,
            private = false,
        )
        userManga.toTrack().status shouldBe Anilist.PLAN_TO_READ

        val alAnime = ALAnime(
            remoteId = 1L,
            title = "Anime",
            imageUrl = "",
            description = null,
            format = "",
            publishingStatus = "",
            startDateFuzzy = 0L,
            totalEpisodes = 0L,
            averageScore = 0,
            studios = ALStudios(emptyList()),
        )
        val userAnime = ALUserAnime(
            libraryId = 1L,
            listStatus = "SURPRISE",
            scoreRaw = 0,
            episodesSeen = 0,
            startDateFuzzy = 0L,
            completedDateFuzzy = 0L,
            anime = alAnime,
            private = false,
        )
        userAnime.toTrack().status shouldBe Anilist.PLAN_TO_WATCH

        mangaTrack(77L).toAnilistApiStatus() shouldBe "PLANNING"
        mangaTrack(77L).toKitsuApiStatus() shouldBe "planned"
        animeTrack(77L).toSimklStatus() shouldBe "plantowatch"
    }

    // endregion

    // region Kitsu link and MangaUpdates text

    @Test
    fun `kitsu library search links to the media id and accepts an unknown status`() {
        val result = json.decodeFromString<KitsuListSearchResult>(
            """{"data":[{"id":555,"attributes":{"status":"mystery","startedAt":null,"finishedAt":null,""" +
                """"ratingTwenty":null,"progress":3,"private":false}}],""" +
                """"included":[{"id":777,"attributes":{"canonicalTitle":"Title","chapterCount":10,""" +
                """"episodeCount":12,"mangaType":"manga","showType":"TV","posterImage":null,"synopsis":null,""" +
                """"startDate":null,"status":"finished"}}]}""",
        )

        val manga = result.firstToMangaTrack()
        manga.remote_id shouldBe 555L
        manga.tracking_url shouldBe "https://kitsu.app/manga/777"
        manga.status shouldBe Kitsu.PLAN_TO_READ

        val anime = result.firstToAnimeTrack()
        anime.remote_id shouldBe 555L
        anime.tracking_url shouldBe "https://kitsu.app/anime/777"
        anime.status shouldBe Kitsu.PLAN_TO_WATCH
    }

    @Test
    fun `mangaupdates search result shows nothing for a missing type or year`() {
        // title/description stay null: htmlDecode uses android.text.Html, which is not mocked in JVM tests
        val empty = MURecord(seriesId = 1L).toTrackSearch(1L)
        empty.publishing_type shouldBe ""
        empty.start_date shouldBe ""

        val filled = MURecord(seriesId = 2L, type = "Novel", year = "2020").toTrackSearch(1L)
        filled.publishing_type shouldBe "Novel"
        filled.start_date shouldBe "2020"
    }

    // endregion

    private fun mangaTrack(status: Long): MangaTrack = mockk<MangaTrack>().also {
        every { it.status } returns status
    }

    private fun animeTrack(status: Long): AnimeTrack = mockk<AnimeTrack>().also {
        every { it.status } returns status
    }
}
