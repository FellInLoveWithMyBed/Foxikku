package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.backupChapterMapper
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.jupiter.api.Test
import tachiyomi.data.MemoColumnAdapter

class ChapterMemoBackupTest {

    private val memo = buildJsonObject {
        put("sourceKey", JsonPrimitive("value"))
    }

    @Test
    fun `chapter backup mapper keeps the memo`() {
        val backupChapter = backupChapterMapper(
            1L,
            2L,
            "url",
            "Chapter 1",
            null,
            true,
            true,
            3L,
            1.0,
            4L,
            10L,
            20L,
            30L,
            5L,
            0L,
            memo,
        )

        backupChapter.memo shouldBe MemoColumnAdapter.encode(memo)
        backupChapter.toChapterImpl().memo shouldBe memo
    }

    @Test
    fun `chapter backup with no memo restores an empty memo`() {
        val backupChapter = BackupChapter(url = "url", name = "Chapter 1")

        backupChapter.toChapterImpl().memo shouldBe JsonObject(emptyMap())
    }
}
