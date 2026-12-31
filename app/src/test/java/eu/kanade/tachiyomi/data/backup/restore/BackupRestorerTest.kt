package eu.kanade.tachiyomi.data.backup.restore

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.CustomButtonRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionsRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.FeedRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaExtensionRepoRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.SavedSearchRestorer
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPOutputStream

class BackupRestorerTest {

    private val context = mockk<Context>(relaxed = true)
    private val resolver = mockk<ContentResolver>()
    private val uri = mockk<Uri>()
    private val notifier = mockk<BackupNotifier>(relaxed = true)
    private val animeCategoriesRestorer = mockk<AnimeCategoriesRestorer>(relaxed = true)
    private val mangaCategoriesRestorer = mockk<MangaCategoriesRestorer>(relaxed = true)
    private val preferenceRestorer = mockk<PreferenceRestorer>(relaxed = true)
    private val animeExtensionStoreRestorer = mockk<AnimeExtensionStoreRestorer>(relaxed = true)
    private val mangaExtensionRepoRestorer = mockk<MangaExtensionRepoRestorer>(relaxed = true)
    private val customButtonRestorer = mockk<CustomButtonRestorer>(relaxed = true)
    private val animeRestorer = mockk<AnimeRestorer>(relaxed = true)
    private val mangaRestorer = mockk<MangaRestorer>(relaxed = true)
    private val extensionsRestorer = mockk<ExtensionsRestorer>(relaxed = true)
    private val savedSearchRestorer = mockk<SavedSearchRestorer>(relaxed = true)
    private val feedRestorer = mockk<FeedRestorer>(relaxed = true)

    @Test
    fun `restore skips every part that the options turn off`(): Unit = runBlocking {
        val file = backupFile(allPartsBackup())
        val restorer = restorer()

        restorer.restore(
            uri,
            RestoreOptions(
                libraryEntries = false,
                categories = false,
                appSettings = false,
                extensionStores = false,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
            ),
        )

        coVerify(exactly = 0) { animeCategoriesRestorer(any()) }
        coVerify(exactly = 0) { mangaCategoriesRestorer(any()) }
        coVerify(exactly = 0) { preferenceRestorer.restoreApp(any(), any()) }
        coVerify(exactly = 0) { preferenceRestorer.restoreSource(any()) }
        coVerify(exactly = 0) { animeRestorer.restore(any(), any(), any()) }
        coVerify(exactly = 0) { mangaRestorer.restore(any(), any()) }
        coVerify(exactly = 0) { animeExtensionStoreRestorer(any()) }
        coVerify(exactly = 0) { mangaExtensionRepoRestorer(any()) }
        coVerify(exactly = 0) { customButtonRestorer(any()) }
        coVerify(exactly = 0) { savedSearchRestorer.restoreSavedSearches(any()) }
        coVerify(exactly = 0) { feedRestorer.restoreFeeds(any()) }
        verify(exactly = 0) { extensionsRestorer.restoreExtensions(any()) }
        verify(exactly = 1) { notifier.showRestoreComplete(any(), 0, any(), any(), true) }
        file.delete()
    }

    @Test
    fun `restore runs the selected parts and withholds categories when categories are off`(): Unit = runBlocking {
        val backup = allPartsBackup()
        val file = backupFile(backup)
        val restorer = restorer()

        restorer.restore(
            uri,
            RestoreOptions(
                libraryEntries = true,
                categories = false,
                appSettings = true,
                extensionStores = true,
                customButtons = true,
                sourceSettings = true,
                extensions = true,
            ),
        )

        coVerify(exactly = 0) { animeCategoriesRestorer(any()) }
        coVerify(exactly = 0) { mangaCategoriesRestorer(any()) }
        coVerify(exactly = 1) { mangaRestorer.restore(any(), emptyList()) }
        coVerify(exactly = 1) { animeRestorer.restore(any(), emptyList(), any()) }
        coVerify(exactly = 1) { preferenceRestorer.restoreApp(any(), null) }
        coVerify(exactly = 1) { preferenceRestorer.restoreSource(any()) }
        coVerify(exactly = 1) { animeExtensionStoreRestorer(any()) }
        coVerify(exactly = 1) { mangaExtensionRepoRestorer(any()) }
        coVerify(exactly = 1) { customButtonRestorer(any()) }
        coVerify(exactly = 1) { savedSearchRestorer.restoreSavedSearches(any()) }
        coVerify(exactly = 1) { feedRestorer.restoreFeeds(any()) }
        verify(exactly = 1) { extensionsRestorer.restoreExtensions(any()) }
        file.delete()
    }

    @Test
    fun `restore passes the backup categories when categories are on`(): Unit = runBlocking {
        val file = backupFile(allPartsBackup())
        val restorer = restorer()

        restorer.restore(uri, RestoreOptions())

        coVerify(exactly = 1) { mangaCategoriesRestorer(match { it.names() == listOf("Manga cat") }) }
        coVerify(exactly = 1) { animeCategoriesRestorer(match { it.names() == listOf("Anime cat") }) }
        coVerify(exactly = 1) { mangaRestorer.restore(any(), match { it.names() == listOf("Manga cat") }) }
        coVerify(exactly = 1) {
            animeRestorer.restore(any(), match { it.names() == listOf("Anime cat") }, any())
        }
        coVerify(exactly = 1) {
            preferenceRestorer.restoreApp(any(), match { it?.names() == listOf("Manga cat") })
        }
        file.delete()
    }

    @Test
    fun `restore passes saved searches and feeds to the restorers when library entries are on`(): Unit = runBlocking {
        val file = backupFile(allPartsBackup())
        val restorer = restorer()

        restorer.restore(uri, RestoreOptions())

        coVerify(exactly = 1) {
            savedSearchRestorer.restoreSavedSearches(match { it.single().name == "Search" })
        }
        coVerify(exactly = 1) {
            feedRestorer.restoreFeeds(match { it.single().savedSearch?.name == "Search" })
        }
        file.delete()
    }

    @Test
    fun `restore with no extension stores passes empty lists to the default cleanup`(): Unit = runBlocking {
        val backup = Backup(
            backupManga = listOf(BackupManga(source = 1L, url = "manga", title = "Manga", favorite = true)),
            isLegacy = false,
        )
        val file = backupFile(backup)
        val restorer = restorer()

        restorer.restore(
            uri,
            RestoreOptions(
                libraryEntries = false,
                categories = false,
                appSettings = false,
                extensionStores = true,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
            ),
        )

        coVerify(exactly = 1) { animeExtensionStoreRestorer.removeDefaultStoresMissingFrom(emptyList()) }
        coVerify(exactly = 1) { mangaExtensionRepoRestorer.removeDefaultReposMissingFrom(emptyList()) }
        file.delete()
    }

    @Test
    fun `restore with a custom repo list still runs the default cleanup`(): Unit = runBlocking {
        val file = backupFile(allPartsBackup())
        val restorer = restorer()

        restorer.restore(uri, RestoreOptions())

        coVerify(exactly = 1) {
            animeExtensionStoreRestorer.removeDefaultStoresMissingFrom(listOf("https://store.example"))
        }
        coVerify(exactly = 1) {
            mangaExtensionRepoRestorer.removeDefaultReposMissingFrom(listOf("https://repo.example"))
        }
        file.delete()
    }

    @Test
    fun `restore waits for categories before library entries`(): Unit = runBlocking {
        val categoriesStarted = CompletableDeferred<Unit>()
        val releaseCategories = CompletableDeferred<Unit>()
        val restored = mutableListOf<String>()
        coEvery { mangaCategoriesRestorer(any()) } coAnswers {
            categoriesStarted.complete(Unit)
            releaseCategories.await()
        }
        coEvery { mangaRestorer.restore(any(), any()) } answers { restored += "manga" }
        coEvery { animeRestorer.restore(any(), any(), any()) } answers { restored += "anime" }
        val file = backupFile(allPartsBackup())
        val restorer = restorer()

        val job = launch { restorer.restore(uri, RestoreOptions()) }
        categoriesStarted.await()
        delay(100)
        restored shouldBe emptyList()

        releaseCategories.complete(Unit)
        job.join()
        restored.toSet() shouldBe setOf("anime", "manga")
        file.delete()
    }

    @Test
    fun `restore logs the anime source name for an anime restore error`(@TempDir cacheDir: File): Unit = runBlocking {
        val backup = Backup(
            backupAnime = listOf(BackupAnime(source = 2L, url = "anime", title = "Anime", favorite = true)),
            backupAnimeSources = listOf(BackupAnimeSource(name = "AnimeSource", sourceId = 2L)),
            isLegacy = false,
        )
        val file = backupFile(backup)
        every { context.externalCacheDir } returns cacheDir
        val restorer = restorer()
        coEvery { animeRestorer.restore(any(), any(), any()) } throws IllegalStateException("boom")

        restorer.restore(
            uri,
            RestoreOptions(
                libraryEntries = true,
                categories = false,
                appSettings = false,
                extensionStores = false,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
            ),
        )

        File(cacheDir, "aniyomi_restore_error.txt").readText().contains("[AnimeSource]") shouldBe true
        verify(exactly = 1) { notifier.showRestoreComplete(any(), 1, any(), "aniyomi_restore_error.txt", true) }
        file.delete()
    }

    @Test
    fun `restore keeps other sections and reports a failed section`(@TempDir cacheDir: File): Unit = runBlocking {
        val file = backupFile(allPartsBackup())
        every { context.externalCacheDir } returns cacheDir
        val restorer = restorer()
        coEvery { savedSearchRestorer.restoreSavedSearches(any()) } throws IllegalStateException("search failed")

        restorer.restore(uri, RestoreOptions())

        coVerify(exactly = 1) { savedSearchRestorer.restoreSavedSearches(any()) }
        coVerify(exactly = 1) { feedRestorer.restoreFeeds(any()) }
        coVerify(exactly = 1) { mangaRestorer.restore(any(), any()) }
        coVerify(exactly = 1) { preferenceRestorer.restoreApp(any(), any()) }
        File(cacheDir, "aniyomi_restore_error.txt").readText().contains("Saved searches: search failed") shouldBe true
        verify(exactly = 1) { notifier.showRestoreComplete(any(), 1, any(), "aniyomi_restore_error.txt", true) }
        file.delete()
    }

    @Test
    fun `restore keeps good entries when one entry fails`(@TempDir cacheDir: File): Unit = runBlocking {
        val backup = Backup(
            backupManga = listOf(
                BackupManga(source = 1L, url = "good", title = "Good", favorite = true),
                BackupManga(source = 1L, url = "bad", title = "Bad", favorite = true),
            ),
            isLegacy = false,
        )
        val file = backupFile(backup)
        every { context.externalCacheDir } returns cacheDir
        val restorer = restorer()
        val restored = mutableListOf<String>()
        coEvery { mangaRestorer.restore(match { it.title == "Bad" }, any()) } throws IllegalStateException("broken")
        coEvery { mangaRestorer.restore(match { it.title == "Good" }, any()) } answers { restored += "Good" }

        restorer.restore(
            uri,
            RestoreOptions(
                libraryEntries = true,
                categories = false,
                appSettings = false,
                extensionStores = false,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
            ),
        )

        restored shouldBe listOf("Good")
        File(cacheDir, "aniyomi_restore_error.txt").readText().contains("Bad [1]: broken") shouldBe true
        verify(exactly = 1) { notifier.showRestoreComplete(any(), 1, any(), "aniyomi_restore_error.txt", true) }
        file.delete()
    }

    private fun backupFile(backup: Backup): File {
        val encoded = ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(encoded) }
        val bytes = output.toByteArray()
        val file = File.createTempFile("backup-restorer", ".tachibk")
        file.writeBytes(bytes)
        every { context.contentResolver } returns resolver
        every { resolver.openInputStream(uri) } answers { FileInputStream(file) }
        return file
    }

    private fun restorer() = BackupRestorer(
        context = context,
        notifier = notifier,
        isSync = true,
        animeCategoriesRestorer = animeCategoriesRestorer,
        mangaCategoriesRestorer = mangaCategoriesRestorer,
        preferenceRestorer = preferenceRestorer,
        animeExtensionStoreRestorer = animeExtensionStoreRestorer,
        mangaExtensionRepoRestorer = mangaExtensionRepoRestorer,
        customButtonRestorer = customButtonRestorer,
        animeRestorer = animeRestorer,
        mangaRestorer = mangaRestorer,
        extensionsRestorer = extensionsRestorer,
        savedSearchRestorer = savedSearchRestorer,
        feedRestorer = feedRestorer,
        backupDecoder = BackupDecoder(context, ProtoBuf.Default),
    ).also {
        coEvery { animeRestorer.sortByNew(any()) } answers { firstArg() }
        coEvery { mangaRestorer.sortByNew(any()) } answers { firstArg() }
    }

    private fun allPartsBackup() = Backup(
        backupManga = listOf(BackupManga(source = 1L, url = "manga", title = "Manga", favorite = true)),
        backupCategories = listOf(BackupCategory(name = "Manga cat", order = 0, id = 1L)),
        backupSources = emptyList(),
        backupPreferences = listOf(BackupPreference("theme", StringPreferenceValue("dark"))),
        backupSourcePreferences = listOf(
            BackupSourcePreferences("src", listOf(BackupPreference("key", StringPreferenceValue("value")))),
        ),
        backupMangaExtensionRepo = listOf(
            BackupExtensionRepos(
                baseUrl = "https://repo.example",
                name = "Repo",
                shortName = null,
                website = "https://repo.example",
                signingKeyFingerprint = "fingerprint",
            ),
        ),
        isLegacy = false,
        backupAnime = listOf(BackupAnime(source = 2L, url = "anime", title = "Anime", favorite = true)),
        backupAnimeCategories = listOf(BackupCategory(name = "Anime cat", order = 0, id = 1L)),
        backupAnimeSources = emptyList(),
        backupExtensions = listOf(BackupExtension(pkgName = "pkg", apk = byteArrayOf(1))),
        backupAnimeExtensionStores = listOf(
            BackupExtensionStore(
                indexUrl = "https://store.example",
                name = "Store",
                badgeLabel = null,
                signingKey = "key",
                contactWebsite = "https://store.example",
                contactDiscord = null,
                isLegacy = false,
                extensionListUrl = null,
            ),
        ),
        backupCustomButton = listOf(
            BackupCustomButtons(
                name = "Button",
                isFavorite = false,
                sortIndex = 0L,
                content = "content",
                longPressContent = "",
                onStartup = "",
            ),
        ),
        backupSavedSearches = listOf(
            BackupSavedSearch(name = "Search", query = "q", filterList = "[]", source = 1L),
        ),
        backupFeeds = listOf(
            BackupFeed(
                source = 1L,
                global = true,
                savedSearch = BackupSavedSearch(name = "Search", query = "q", filterList = "[]", source = 1L),
            ),
        ),
    )

    private fun List<BackupCategory>.names() = map { it.name }
}
