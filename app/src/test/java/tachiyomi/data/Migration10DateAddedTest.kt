package tachiyomi.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Ranger round 9 L1: migration 10 must set date_added from each manga's own earliest chapter.
 */
class Migration10DateAddedTest {

    @Test
    fun `migration 10 sets date added from the earliest chapter of each manga`() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            driver.execute(null, "CREATE TABLE mangas (_id INTEGER NOT NULL PRIMARY KEY)", 0)
            driver.execute(
                null,
                "CREATE TABLE chapters (_id INTEGER NOT NULL PRIMARY KEY, manga_id INTEGER NOT NULL, " +
                    "date_fetch INTEGER NOT NULL DEFAULT 0)",
                0,
            )
            driver.execute(null, "INSERT INTO mangas (_id) VALUES (1)", 0)
            driver.execute(null, "INSERT INTO mangas (_id) VALUES (2)", 0)
            driver.execute(null, "INSERT INTO mangas (_id) VALUES (3)", 0)
            driver.execute(null, "INSERT INTO chapters (_id, manga_id, date_fetch) VALUES (10, 1, 500)", 0)
            driver.execute(null, "INSERT INTO chapters (_id, manga_id, date_fetch) VALUES (11, 1, 200)", 0)
            driver.execute(null, "INSERT INTO chapters (_id, manga_id, date_fetch) VALUES (12, 2, 900)", 0)
            driver.execute(null, "INSERT INTO chapters (_id, manga_id, date_fetch) VALUES (13, 2, 950)", 0)

            // 10.sqm runs when the database goes from version 10 to 11 (SQLDelight numbering)
            Database.Schema.migrate(driver, oldVersion = 10L, newVersion = 11L)

            val rows = driver.executeQuery(
                identifier = null,
                sql = "SELECT _id, date_added FROM mangas ORDER BY _id",
                mapper = { cursor ->
                    val values = mutableListOf<Pair<Long, Long>>()
                    while (cursor.next().value) {
                        values += cursor.getLong(0)!! to cursor.getLong(1)!!
                    }
                    QueryResult.Value(values)
                },
                parameters = 0,
            ).value

            rows shouldBe listOf(1L to 200L, 2L to 900L, 3L to 0L)
        } finally {
            driver.close()
        }
    }
}
