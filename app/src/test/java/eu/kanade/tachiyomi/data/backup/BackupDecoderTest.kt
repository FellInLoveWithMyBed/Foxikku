package eu.kanade.tachiyomi.data.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream

class BackupDecoderTest {

    private val context = mockk<Context>(relaxed = true)
    private val resolver = mockk<ContentResolver>()
    private val uri = mockk<Uri>()
    private val decoder = BackupDecoder(context, ProtoBuf.Default)

    @Test
    fun `decodes a gzip backup`() {
        val backup = Backup(
            backupManga = listOf(BackupManga(source = 1L, url = "manga", title = "Manga", favorite = true)),
            backupPreferences = listOf(BackupPreference("theme", StringPreferenceValue("dark"))),
            isLegacy = false,
        )

        decodeBytes(gzip(ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup))) shouldBe backup
    }

    @Test
    fun `decodes a plain backup`() {
        val backup = Backup(
            backupManga = listOf(BackupManga(source = 1L, url = "manga", title = "Manga", favorite = true)),
            isLegacy = false,
        )

        decodeBytes(ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)) shouldBe backup
    }

    @Test
    fun `decodes a legacy anime backup`() {
        val legacy = LegacyBackup(
            backupManga = listOf(BackupManga(source = 1L, url = "legacy", title = "Legacy", favorite = true)),
            backupAnimeSources = listOf(BackupAnimeSource(name = "Anime source", sourceId = 2L)),
        )

        val decoded = decodeBytes(ProtoBuf.Default.encodeToByteArray(LegacyBackup.serializer(), legacy))

        decoded.isLegacy shouldBe false
        decoded.backupManga.map { it.url } shouldBe listOf("legacy")
        decoded.backupAnimeSources shouldBe listOf(BackupAnimeSource(name = "Anime source", sourceId = 2L))
    }

    @Test
    fun `decodes categories and source preferences`() {
        val backup = Backup(
            backupCategories = listOf(BackupCategory(name = "Cat", order = 1, id = 2L)),
            isLegacy = false,
        )

        val decoded = decodeBytes(gzip(ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)))

        decoded.backupCategories.map { it.name to it.order } shouldBe listOf("Cat" to 1L)
    }

    @Test
    fun `decodes saved searches and feeds`() {
        val savedSearch = BackupSavedSearch(name = "Search", query = "q", filterList = "[\"f\"]", source = 7L)
        val backup = Backup(
            backupSavedSearches = listOf(savedSearch),
            backupFeeds = listOf(
                BackupFeed(source = 7L, global = true, savedSearch = savedSearch),
                BackupFeed(source = 8L, global = true),
            ),
            isLegacy = false,
        )

        val decoded = decodeBytes(gzip(ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)))

        decoded.backupSavedSearches shouldBe listOf(savedSearch)
        decoded.backupFeeds shouldBe listOf(
            BackupFeed(source = 7L, global = true, savedSearch = savedSearch),
            BackupFeed(source = 8L, global = true),
        )
    }

    @Test
    fun `rejects a json file`() {
        shouldThrow<IOException> { decodeBytes("{}".toByteArray()) }
    }

    @Test
    fun `rejects unknown bytes`() {
        shouldThrow<IOException> { decodeBytes(byteArrayOf(0x01, 0x02, 0x03)) }
    }

    @Test
    fun `rejects a gzip file with unknown data`() {
        shouldThrow<IOException> { decodeBytes(gzip("{}".toByteArray())) }
    }

    @Test
    fun `rejects a truncated gzip file with a clear IO error`() {
        val bytes = gzip(
            ProtoBuf.Default.encodeToByteArray(
                Backup.serializer(),
                Backup(
                    backupManga = listOf(BackupManga(source = 1L, url = "manga", title = "Manga", favorite = true)),
                    isLegacy = false,
                ),
            ),
        )
        shouldThrow<IOException> { decodeBytes(bytes.dropLast(8).toByteArray()) }
    }

    @Test
    fun `rejects a missing input stream with a clear IO error`() {
        every { context.contentResolver } returns resolver
        every { resolver.openInputStream(uri) } returns null
        shouldThrow<IOException> { decoder.decode(uri) }
    }

    @Test
    fun `rejects a backup with only unknown schema fields`() {
        // Field 999, varint value 1: a valid protobuf message that this backup schema does not know.
        val unknownOnly = byteArrayOf(0xB8.toByte(), 0x3E, 0x01)
        shouldThrow<IOException> { decodeBytes(unknownOnly) }
    }

    @Test
    fun `accepts an empty backup written by this app`() {
        val decoded = decodeBytes(
            ProtoBuf.Default.encodeToByteArray(Backup.serializer(), Backup(isLegacy = false)),
        )
        decoded.backupManga shouldBe emptyList()
        decoded.isLegacy shouldBe false
    }

    private fun decodeBytes(bytes: ByteArray): Backup {
        val file = File.createTempFile("backup-decoder", ".tachibk")
        try {
            file.writeBytes(bytes)
            every { context.contentResolver } returns resolver
            every { resolver.openInputStream(uri) } answers { FileInputStream(file) }
            return decoder.decode(uri)
        } finally {
            file.delete()
        }
    }

    private fun gzip(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(bytes) }
        return output.toByteArray()
    }
}
