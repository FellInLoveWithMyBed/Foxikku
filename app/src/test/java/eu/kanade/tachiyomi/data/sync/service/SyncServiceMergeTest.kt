package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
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
