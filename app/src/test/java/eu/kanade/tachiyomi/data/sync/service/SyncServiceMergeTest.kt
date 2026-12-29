package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference

class SyncServiceMergeTest {

    @Test
    fun `merge drops remote plain and obsolete secrets when this device does not sync private settings`() {
        val merged = service(privateSettings = false)
            .merge(localBackupWithTheme(), remoteBackupWithSecrets())
            .backup!!

        merged.backupPreferences.associate { it.key to it.value } shouldBe mapOf(
            "theme" to StringPreferenceValue("local"),
        )
    }

    @Test
    fun `merge moves remote plain secrets to private keys when this device syncs private settings`() {
        val merged = service(privateSettings = true)
            .merge(localBackupWithTheme(), remoteBackupWithSecrets())
            .backup!!

        merged.backupPreferences.associate { it.key to it.value } shouldBe mapOf(
            "theme" to StringPreferenceValue("local"),
            Preference.privateKey("connection_webdav_password") to StringPreferenceValue("dav-pass"),
        )
    }

    @Test
    fun `merge takes a newer remote favorite change over a higher local version`() {
        val local = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Title",
                        author = "Author",
                        version = 5L,
                        favorite = true,
                        favoriteModifiedAt = 100L,
                        dateAdded = 1000L,
                    ),
                ),
            ),
        )
        val remote = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Title",
                        author = "Author",
                        version = 1L,
                        favorite = false,
                        favoriteModifiedAt = 200L,
                        dateAdded = 50L,
                    ),
                ),
            ),
        )

        val merged = service().merge(local, remote).backup!!.backupManga.single()

        merged.favorite shouldBe false
        merged.favoriteModifiedAt shouldBe 200L
        merged.dateAdded shouldBe 50L
        merged.version shouldBe 5L
    }

    @Test
    fun `merge keeps a local favorite change when the remote one is older`() {
        val local = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Title",
                        author = "Author",
                        version = 1L,
                        favorite = true,
                        favoriteModifiedAt = 200L,
                        dateAdded = 1000L,
                    ),
                ),
            ),
        )
        val remote = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Title",
                        author = "Author",
                        version = 5L,
                        favorite = false,
                        favoriteModifiedAt = 100L,
                        dateAdded = 50L,
                    ),
                ),
            ),
        )

        val merged = service().merge(local, remote).backup!!.backupManga.single()

        merged.favorite shouldBe true
        merged.favoriteModifiedAt shouldBe 200L
        merged.dateAdded shouldBe 1000L
        merged.version shouldBe 5L
    }

    @Test
    fun `merge takes the newer change when both devices bump the same entry to the same version`() {
        val local = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Old title",
                        author = "Local author",
                        description = "Local description",
                        version = 6L,
                        lastModifiedAt = 100L,
                    ),
                ),
                backupAnime = listOf(
                    BackupAnime(
                        source = 2L,
                        url = "a1",
                        title = "Old anime",
                        version = 4L,
                        lastModifiedAt = 100L,
                    ),
                ),
            ),
        )
        val remote = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "New title",
                        author = "Remote author",
                        description = "Remote description",
                        version = 6L,
                        lastModifiedAt = 200L,
                    ).apply {
                        chapters = listOf(BackupChapter(url = "c1", name = "Chapter 1", read = true))
                    },
                ),
                backupCategories = listOf(BackupCategory(name = "Cat", order = 1, id = 5L)),
                backupAnime = listOf(
                    BackupAnime(
                        source = 2L,
                        url = "a1",
                        title = "New anime",
                        version = 4L,
                        lastModifiedAt = 200L,
                    ),
                ),
            ),
        )

        val merged = service().merge(local, remote).backup!!

        val manga = merged.backupManga.single()
        manga.title shouldBe "New title"
        manga.author shouldBe "Remote author"
        manga.description shouldBe "Remote description"
        manga.version shouldBe 6L
        manga.lastModifiedAt shouldBe 200L
        manga.chapters.single().read shouldBe true
        merged.backupAnime.single().title shouldBe "New anime"
    }

    @Test
    fun `merge keeps the local entry when both devices changed it at the same time`() {
        val local = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Local title",
                        version = 6L,
                        lastModifiedAt = 200L,
                    ),
                ),
            ),
        )
        val remote = SyncData(
            backup = Backup(
                backupManga = listOf(
                    BackupManga(
                        source = 1L,
                        url = "m1",
                        title = "Remote title",
                        version = 6L,
                        lastModifiedAt = 200L,
                    ),
                ),
            ),
        )

        val merged = service().merge(local, remote).backup!!.backupManga.single()

        merged.title shouldBe "Local title"
    }

    @Test
    fun `merge unions saved searches and feeds without duplicates`() {
        val localSearch = BackupSavedSearch(name = "Common", query = "q", filterList = "[]", source = 1L)
        val remoteSearch = BackupSavedSearch(name = "Remote", query = "r", filterList = "[]", source = 2L)
        val local = SyncData(
            backup = Backup(
                backupSavedSearches = listOf(localSearch),
                backupFeeds = listOf(BackupFeed(source = 1L, global = true, savedSearch = localSearch)),
            ),
        )
        val remote = SyncData(
            backup = Backup(
                backupSavedSearches = listOf(localSearch, remoteSearch),
                backupFeeds = listOf(
                    BackupFeed(source = 1L, global = true, savedSearch = localSearch),
                    BackupFeed(source = 2L, global = false, savedSearch = remoteSearch),
                ),
            ),
        )

        val merged = service().merge(local, remote).backup!!

        merged.backupSavedSearches shouldBe listOf(localSearch, remoteSearch)
        merged.backupFeeds shouldBe listOf(
            BackupFeed(source = 1L, global = true, savedSearch = localSearch),
            BackupFeed(source = 2L, global = false, savedSearch = remoteSearch),
        )
    }

    private fun localBackupWithTheme() = SyncData(
        backup = Backup(
            backupPreferences = listOf(
                BackupPreference("theme", StringPreferenceValue("local")),
            ),
        ),
    )

    private fun remoteBackupWithSecrets() = SyncData(
        backup = Backup(
            backupPreferences = listOf(
                BackupPreference("theme", StringPreferenceValue("remote")),
                BackupPreference("connection_webdav_password", StringPreferenceValue("dav-pass")),
                BackupPreference("webdav_password", StringPreferenceValue("old-pass")),
            ),
        ),
    )

    private fun service(privateSettings: Boolean = false): TestSyncService {
        val preferences = SyncPreferences(FakePreferenceStore()).apply {
            setSyncSettings(getSyncSettings().copy(privateSettings = privateSettings))
        }
        return TestSyncService(preferences)
    }

    private class TestSyncService(syncPreferences: SyncPreferences) : SyncService(
        context = mockk<Context>(relaxed = true),
        json = Json { encodeDefaults = true },
        syncPreferences = syncPreferences,
    ) {
        override suspend fun doSync(syncData: SyncData): Backup? = null

        fun merge(local: SyncData, remote: SyncData): SyncData = mergeSyncData(local, remote)
    }
}
