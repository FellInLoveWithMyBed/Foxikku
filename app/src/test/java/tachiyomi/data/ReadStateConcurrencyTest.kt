package tachiyomi.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import data.Chapters
import data.History
import data.Mangas
import dataanime.Animehistory
import dataanime.Animes
import dataanime.Episodes
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.mi.data.AnimeDatabase
import java.util.Date

class ReadStateConcurrencyTest {

    @Test
    fun `chapter progress does not clear read or lower last page after sync`() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.create(driver).value
            val db = Database(
                driver,
                chaptersAdapter = Chapters.Adapter(MemoColumnAdapter),
                historyAdapter = History.Adapter(DateColumnAdapter),
                mangasAdapter = Mangas.Adapter(StringListColumnAdapter, MangaUpdateStrategyColumnAdapter),
            )
            driver.execute(
                null,
                "INSERT INTO mangas (_id, source, url, title, status, favorite, initialized, viewer, chapter_flags, " +
                    "cover_last_modified, date_added) VALUES (1, 1, 'm', 'M', 0, 1, 1, 0, 0, 0, 0)",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO chapters (_id, manga_id, url, name, read, bookmark, last_page_read, chapter_number, " +
                    "source_order, date_fetch, date_upload) VALUES (10, 1, 'c', 'C', 0, 0, 0, 1, 0, 0, 0)",
                0,
            )

            db.chaptersQueries.updateProgress(read = null, lastPageRead = 2, chapterId = 10).value
            db.chaptersQueries.getChapterById(10).executeAsOne().let {
                it.read shouldBe false
                it.last_page_read shouldBe 2L
            }

            // Sync lands mid-read: read is marked and page moves ahead.
            db.chaptersQueries.updateProgress(read = true, lastPageRead = 8, chapterId = 10).value
            // Stale reader progress arrives late with an unread marker and an older page.
            db.chaptersQueries.updateProgress(read = null, lastPageRead = 3, chapterId = 10).value
            db.chaptersQueries.getChapterById(10).executeAsOne().let {
                it.read shouldBe true
                it.last_page_read shouldBe 8L
            }
        } finally {
            driver.close()
        }
    }

    @Test
    fun `manga history keeps one row with the newest read time and adds the duration`() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.create(driver).value
            val db = Database(
                driver,
                chaptersAdapter = Chapters.Adapter(MemoColumnAdapter),
                historyAdapter = History.Adapter(DateColumnAdapter),
                mangasAdapter = Mangas.Adapter(StringListColumnAdapter, MangaUpdateStrategyColumnAdapter),
            )
            driver.execute(
                null,
                "INSERT INTO mangas (_id, source, url, title, status, favorite, initialized, viewer, chapter_flags, " +
                    "cover_last_modified, date_added) VALUES (1, 1, 'm', 'M', 0, 1, 1, 0, 0, 0, 0)",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO chapters (_id, manga_id, url, name, read, bookmark, last_page_read, chapter_number, " +
                    "source_order, date_fetch, date_upload) VALUES (10, 1, 'c', 'C', 0, 0, 0, 1, 0, 0, 0)",
                0,
            )

            db.historyQueries.upsert(chapterId = 10, readAt = Date(5_000), time_read = 10).value
            db.historyQueries.upsert(chapterId = 10, readAt = Date(3_000), time_read = 5).value
            val rows = db.historyQueries.getHistoryByMangaId(1).executeAsList()
            rows.size shouldBe 1
            rows.single().last_read shouldBe Date(5_000)
            rows.single().time_read shouldBe 15L
        } finally {
            driver.close()
        }
    }

    @Test
    fun `episode progress keeps seen and the furthest second after sync`() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            AnimeDatabase.Schema.create(driver).value
            val db = AnimeDatabase(
                driver,
                animehistoryAdapter = Animehistory.Adapter(DateColumnAdapter),
                animesAdapter = Animes.Adapter(
                    StringListColumnAdapter,
                    AnimeUpdateStrategyColumnAdapter,
                    FetchTypeColumnAdapter,
                    MemoColumnAdapter,
                ),
                episodesAdapter = Episodes.Adapter(MemoColumnAdapter),
            )
            driver.execute(
                null,
                "INSERT INTO animes (_id, source, url, title, status, favorite, initialized, viewer, episode_flags, " +
                    "cover_last_modified, date_added, season_flags, season_number, season_source_order, " +
                    "background_last_modified) VALUES (1, 1, 'a', 'A', 0, 1, 1, 0, 0, 0, 0, 0, 1, 0, 0)",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO episodes (_id, anime_id, url, name, seen, bookmark, last_second_seen, total_seconds, " +
                    "episode_number, source_order, date_fetch, date_upload, fillermark) " +
                    "VALUES (10, 1, 'e', 'E', 0, 0, 0, 1_000, 1, 0, 0, 0, 0)",
                0,
            )

            db.episodesQueries.updateProgress(
                seen = null,
                lastSecondSeen = 2_000,
                totalSeconds = 10_000,
                episodeId = 10,
            ).value
            db.episodesQueries.updateProgress(
                seen = true,
                lastSecondSeen = 8_000,
                totalSeconds = 10_000,
                episodeId = 10,
            ).value
            // A stale save from another player arrives late with seen=false and an older second.
            db.episodesQueries.updateProgress(
                seen = null,
                lastSecondSeen = 3_000,
                totalSeconds = 10_000,
                episodeId = 10,
            ).value
            db.episodesQueries.getEpisodeById(10).executeAsOne().let {
                it.seen shouldBe true
                it.last_second_seen shouldBe 8_000L
            }

            db.animehistoryQueries.upsert(episodeId = 10, seenAt = Date(5_000)).value
            db.animehistoryQueries.upsert(episodeId = 10, seenAt = Date(3_000)).value
            val history = db.animehistoryQueries.getHistoryByAnimeId(1).executeAsList()
            history.size shouldBe 1
            history.single().last_seen shouldBe Date(5_000)
        } finally {
            driver.close()
        }
    }
}
