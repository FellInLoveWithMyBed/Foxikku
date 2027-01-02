package tachiyomi.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DatabaseMigrationTest {

    @Test
    fun `migrating an old database adds the custom manga info columns to libraryView`() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            createOldDatabase(driver)

            Database.Schema.version shouldBe 39L
            Database.Schema.migrate(driver, oldVersion = 34L, newVersion = Database.Schema.version)

            driver.execute(null, "INSERT INTO mangas (_id, favorite) VALUES (1, 1)", 0)
            driver.execute(
                null,
                "INSERT INTO custom_manga_info (manga_id, title, genre) VALUES (1, 'Edited', '[\"Action\"]')",
                0,
            )

            val row = driver.executeQuery(
                identifier = null,
                sql = "SELECT custom_title, custom_genre FROM libraryView WHERE _id = 1",
                mapper = { cursor ->
                    QueryResult.Value(
                        if (cursor.next().value) {
                            cursor.getString(0) to cursor.getString(1)
                        } else {
                            null
                        },
                    )
                },
                parameters = 0,
            ).value

            row shouldBe ("Edited" to "[\"Action\"]")
        } finally {
            driver.close()
        }
    }

    private fun createOldDatabase(driver: JdbcSqliteDriver) {
        listOf(
            "CREATE TABLE mangas (_id INTEGER NOT NULL PRIMARY KEY, source INTEGER NOT NULL DEFAULT 0, favorite INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE chapters (" +
                "_id INTEGER NOT NULL PRIMARY KEY, manga_id INTEGER NOT NULL, read INTEGER NOT NULL DEFAULT 0, " +
                "bookmark INTEGER NOT NULL DEFAULT 0, date_fetch INTEGER NOT NULL DEFAULT 0, " +
                "date_upload INTEGER NOT NULL DEFAULT 0, scanlator TEXT)",
            "CREATE TABLE history (" +
                "_id INTEGER NOT NULL PRIMARY KEY, chapter_id INTEGER NOT NULL, last_read INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE excluded_scanlators (manga_id INTEGER NOT NULL, scanlator TEXT NOT NULL)",
            "CREATE TABLE mangas_categories (manga_id INTEGER NOT NULL, category_id INTEGER NOT NULL)",
            "CREATE TABLE extension_repos (base_url TEXT NOT NULL PRIMARY KEY, signing_key_fingerprint TEXT NOT NULL)",
            OLD_LIBRARY_VIEW,
        ).forEach { sql -> driver.execute(null, sql, 0) }
    }

    private companion object {
        val OLD_LIBRARY_VIEW = """
            CREATE VIEW libraryView AS
            SELECT
                M.*,
                coalesce(C.total, 0) AS totalCount,
                coalesce(C.readCount, 0) AS readCount,
                coalesce(C.latestUpload, 0) AS latestUpload,
                coalesce(C.fetchedAt, 0) AS chapterFetchedAt,
                coalesce(C.lastRead, 0) AS lastRead,
                coalesce(C.bookmarkCount, 0) AS bookmarkCount,
                coalesce(MC.category_id, 0) AS category
            FROM mangas M
            LEFT JOIN(
                SELECT
                    chapters.manga_id,
                    count(*) AS total,
                    sum(read) AS readCount,
                    coalesce(max(chapters.date_upload), 0) AS latestUpload,
                    coalesce(max(history.last_read), 0) AS lastRead,
                    coalesce(max(chapters.date_fetch), 0) AS fetchedAt,
                    sum(chapters.bookmark) AS bookmarkCount
                FROM chapters
                LEFT JOIN excluded_scanlators
                ON chapters.manga_id = excluded_scanlators.manga_id
                AND chapters.scanlator = excluded_scanlators.scanlator
                LEFT JOIN history
                ON chapters._id = history.chapter_id
                WHERE excluded_scanlators.scanlator IS NULL
                GROUP BY chapters.manga_id
            ) AS C
            ON M._id = C.manga_id
            LEFT JOIN mangas_categories AS MC
            ON MC.manga_id = M._id
            WHERE M.favorite = 1
        """.trimIndent()
    }
}
