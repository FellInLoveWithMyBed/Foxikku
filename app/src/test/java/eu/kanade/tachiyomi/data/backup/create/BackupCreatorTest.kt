package eu.kanade.tachiyomi.data.backup.create

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeCategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeExtensionStoresBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeSourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.CustomButtonBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.ExtensionsBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.FeedBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaCategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaExtensionRepoBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaSourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.SavedSearchBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.entries.anime.interactor.GetAnimeFavorites
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.interactor.GetMangaFavorites
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.MangaRepository
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

class BackupCreatorTest {

    @Test
    fun `backup writes a gzip file with every selected part and validates it`(@TempDir tempDir: File): Unit =
        runBlocking {
            val fixture = fixture(tempDir)
            val options = BackupOptions(privateSettings = true, extensions = true)

            val result = fixture.creator.backup(fixture.uri, options)

            result shouldBe "file:///backup.tachibk"
            val bytes = fixture.outputFile.readBytes()
            bytes[0] shouldBe 0x1f.toByte()
            bytes[1] shouldBe 0x8b.toByte()
            val backup = BackupDecoder(fixture.context, ProtoBuf.Default).decode(fixture.fileUri)
            backup.backupManga.map { it.url } shouldBe listOf("manga", "extra-manga")
            backup.backupAnime.map { it.url } shouldBe listOf("anime", "extra-anime")
            backup.backupCategories.map { it.name } shouldBe listOf("Manga cat")
            backup.backupAnimeCategories.map { it.name } shouldBe listOf("Anime cat")
            backup.backupPreferences shouldBe listOf(BackupPreference("theme", StringPreferenceValue("dark")))
            backup.backupSourcePreferences.map { it.sourceKey } shouldBe listOf("src")
            backup.backupSavedSearches.map { it.name } shouldBe listOf("Saved")
            backup.backupFeeds.map { it.source } shouldBe listOf(1L)
            verify { fixture.preferenceBackupCreator.createApp(includePrivatePreferences = true) }
            verify { fixture.preferenceBackupCreator.createSource(includePrivatePreferences = true) }
            verify { fixture.animeSourcesBackupCreator(any()) }
            verify { fixture.mangaSourcesBackupCreator(any()) }
            coVerify { fixture.animeExtensionStoresBackupCreator() }
            coVerify { fixture.mangaExtensionRepoBackupCreator() }
            coVerify { fixture.customButtonBackupCreator() }
            coVerify { fixture.savedSearchBackupCreator() }
            coVerify { fixture.feedBackupCreator() }
            verify { fixture.extensionsBackupCreator() }
            verify(exactly = 1) { fixture.validator.validate(fixture.fileUri) }
        }

    @Test
    fun `backup leaves out the parts whose options are off`(@TempDir tempDir: File): Unit = runBlocking {
        val fixture = fixture(tempDir)
        val options = BackupOptions(
            libraryEntries = true,
            categories = false,
            readEntries = false,
            appSettings = false,
            extensionStores = false,
            customButton = false,
            sourceSettings = false,
            privateSettings = false,
            extensions = false,
        )

        fixture.creator.backup(fixture.uri, options)

        val backup = BackupDecoder(fixture.context, ProtoBuf.Default).decode(fixture.fileUri)
        backup.backupManga.map { it.url } shouldBe listOf("manga")
        backup.backupAnime.map { it.url } shouldBe listOf("anime")
        backup.backupCategories shouldBe emptyList()
        backup.backupAnimeCategories shouldBe emptyList()
        backup.backupPreferences shouldBe emptyList()
        backup.backupSourcePreferences shouldBe emptyList()
        backup.backupMangaExtensionRepo shouldBe emptyList()
        backup.backupAnimeExtensionStores shouldBe emptyList()
        backup.backupCustomButton shouldBe emptyList()
        backup.backupExtensions shouldBe emptyList()
        backup.backupSavedSearches.map { it.name } shouldBe listOf("Saved")
        backup.backupFeeds.map { it.source } shouldBe listOf(1L)
        coVerify(exactly = 1) { fixture.savedSearchBackupCreator() }
        coVerify(exactly = 1) { fixture.feedBackupCreator() }
        coVerify(exactly = 0) { fixture.mangaRepository.getReadMangaNotInLibrary() }
        coVerify(exactly = 0) { fixture.animeRepository.getWatchedAnimeNotInLibrary() }
        coVerify(exactly = 0) { fixture.animeCategoriesBackupCreator() }
        coVerify(exactly = 0) { fixture.mangaCategoriesBackupCreator() }
        coVerify(exactly = 0) { fixture.animeExtensionStoresBackupCreator() }
        coVerify(exactly = 0) { fixture.mangaExtensionRepoBackupCreator() }
        coVerify(exactly = 0) { fixture.customButtonBackupCreator() }
        verify(exactly = 0) { fixture.preferenceBackupCreator.createApp(any()) }
        verify(exactly = 0) { fixture.preferenceBackupCreator.createSource(any()) }
        verify(exactly = 0) { fixture.extensionsBackupCreator() }
    }

    @Test
    fun `backup with library entries off writes no manga or anime`(@TempDir tempDir: File): Unit = runBlocking {
        val fixture = fixture(tempDir)
        val options = BackupOptions(
            libraryEntries = false,
            categories = false,
            appSettings = false,
            extensionStores = false,
            customButton = false,
            sourceSettings = false,
            extensions = false,
        )

        fixture.creator.backup(fixture.uri, options)

        val backup = BackupDecoder(fixture.context, ProtoBuf.Default).decode(fixture.fileUri)
        backup.backupManga shouldBe emptyList()
        backup.backupAnime shouldBe emptyList()
        backup.backupSavedSearches shouldBe emptyList()
        backup.backupFeeds shouldBe emptyList()
        coVerify(exactly = 0) { fixture.mangaBackupCreator(any(), any()) }
        coVerify(exactly = 0) { fixture.animeBackupCreator(any(), any()) }
        coVerify(exactly = 0) { fixture.savedSearchBackupCreator() }
        coVerify(exactly = 0) { fixture.feedBackupCreator() }
    }

    @Test
    fun `backup with an empty library still writes a valid file`(@TempDir tempDir: File): Unit = runBlocking {
        val fixture = fixture(tempDir)
        coEvery { fixture.getMangaFavorites.await() } returns emptyList()
        coEvery { fixture.getAnimeFavorites.await() } returns emptyList()
        coEvery { fixture.mangaRepository.getReadMangaNotInLibrary() } returns emptyList()
        coEvery { fixture.animeRepository.getWatchedAnimeNotInLibrary() } returns emptyList()
        coEvery { fixture.mangaCategoriesBackupCreator() } returns emptyList()
        coEvery { fixture.animeCategoriesBackupCreator() } returns emptyList()

        fixture.creator.backup(fixture.uri, BackupOptions())

        val backup = BackupDecoder(fixture.context, ProtoBuf.Default).decode(fixture.fileUri)
        backup.backupManga shouldBe emptyList()
        backup.backupAnime shouldBe emptyList()
        backup.backupCategories shouldBe emptyList()
        backup.backupAnimeCategories shouldBe emptyList()
        backup.backupPreferences shouldBe listOf(BackupPreference("theme", StringPreferenceValue("dark")))
        verify(exactly = 1) { fixture.validator.validate(fixture.fileUri) }
    }

    @Test
    fun `backup deletes the file and rethrows when writing fails`(@TempDir tempDir: File): Unit = runBlocking {
        val fixture = fixture(tempDir)
        every { fixture.uniFile.openOutputStream() } throws IOException("disk full")

        shouldThrow<IOException> { fixture.creator.backup(fixture.uri, BackupOptions()) }

        verify(exactly = 1) { fixture.uniFile.delete() }
        verify(exactly = 0) { fixture.validator.validate(any()) }
    }

    @Test
    fun `auto backup creates a new file and stamps the backup time`(@TempDir tempDir: File): Unit = runBlocking {
        val fixture = fixture(tempDir, isAutoBackup = true)

        fixture.creator.backup(fixture.uri, BackupOptions())

        verify(exactly = 1) { fixture.dir.createFile(any()) }
        fixture.backupPreferences.lastAutoBackupTimestamp().get() shouldBeGreaterThan 0L
        verify(exactly = 1) { fixture.validator.validate(fixture.fileUri) }
    }

    private class CreatorFixture(
        val creator: BackupCreator,
        val context: Context,
        val uri: Uri,
        val fileUri: Uri,
        val uniFile: UniFile,
        val dir: UniFile,
        val outputFile: File,
        val validator: BackupFileValidator,
        val backupPreferences: BackupPreferences,
        val animeCategoriesBackupCreator: AnimeCategoriesBackupCreator,
        val mangaCategoriesBackupCreator: MangaCategoriesBackupCreator,
        val mangaBackupCreator: MangaBackupCreator,
        val animeBackupCreator: AnimeBackupCreator,
        val preferenceBackupCreator: PreferenceBackupCreator,
        val animeExtensionStoresBackupCreator: AnimeExtensionStoresBackupCreator,
        val mangaExtensionRepoBackupCreator: MangaExtensionRepoBackupCreator,
        val customButtonBackupCreator: CustomButtonBackupCreator,
        val animeSourcesBackupCreator: AnimeSourcesBackupCreator,
        val mangaSourcesBackupCreator: MangaSourcesBackupCreator,
        val extensionsBackupCreator: ExtensionsBackupCreator,
        val savedSearchBackupCreator: SavedSearchBackupCreator,
        val feedBackupCreator: FeedBackupCreator,
        val getAnimeFavorites: GetAnimeFavorites,
        val getMangaFavorites: GetMangaFavorites,
        val mangaRepository: MangaRepository,
        val animeRepository: AnimeRepository,
    )

    private fun fixture(tempDir: File, isAutoBackup: Boolean = false): CreatorFixture {
        val context = mockk<Context>(relaxed = true)
        every { context.cacheDir } returns tempDir
        val resolver = mockk<ContentResolver>()
        every { context.contentResolver } returns resolver
        val outputFile = File(tempDir, "backup.tachibk")
        val uri = mockk<Uri>()
        val fileUri = mockk<Uri>()
        every { fileUri.toString() } returns "file:///backup.tachibk"
        val uniFile = mockk<UniFile>()
        every { uniFile.isFile } returns true
        every { uniFile.openOutputStream() } answers { FileOutputStream(outputFile) }
        every { uniFile.uri } returns fileUri
        every { uniFile.delete() } answers { outputFile.delete() }
        every { resolver.openInputStream(fileUri) } answers { FileInputStream(outputFile) }
        val dir = mockk<UniFile>()
        every { dir.listFiles(any()) } returns null
        every { dir.createFile(any()) } returns uniFile

        val validator = mockk<BackupFileValidator>()
        every { validator.validate(any()) } returns BackupFileValidator.Results(emptyList(), emptyList())

        val animeFavorite = Anime.create().copy(source = 10L, url = "anime", title = "Anime", favorite = true)
        val animeExtra = Anime.create().copy(source = 10L, url = "extra-anime", title = "Extra anime")
        val mangaFavorite = Manga.create().copy(source = 1L, url = "manga", title = "Manga", favorite = true)
        val mangaExtra = Manga.create().copy(source = 1L, url = "extra-manga", title = "Extra manga")
        val getAnimeFavorites = mockk<GetAnimeFavorites>()
        coEvery { getAnimeFavorites.await() } returns listOf(animeFavorite)
        val getMangaFavorites = mockk<GetMangaFavorites>()
        coEvery { getMangaFavorites.await() } returns listOf(mangaFavorite)
        val animeRepository = mockk<AnimeRepository>(relaxed = true)
        coEvery { animeRepository.getWatchedAnimeNotInLibrary() } returns listOf(animeExtra)
        val mangaRepository = mockk<MangaRepository>(relaxed = true)
        coEvery { mangaRepository.getReadMangaNotInLibrary() } returns listOf(mangaExtra)

        val animeCategoriesBackupCreator = mockk<AnimeCategoriesBackupCreator>()
        coEvery { animeCategoriesBackupCreator() } returns listOf(
            BackupCategory(name = "Anime cat", order = 0, id = 1L),
        )
        val mangaCategoriesBackupCreator = mockk<MangaCategoriesBackupCreator>()
        coEvery { mangaCategoriesBackupCreator() } returns listOf(
            BackupCategory(name = "Manga cat", order = 0, id = 2L),
        )
        val animeBackupCreator = mockk<AnimeBackupCreator>()
        coEvery { animeBackupCreator(any(), any()) } answers {
            firstArg<List<Anime>>().map {
                BackupAnime(source = it.source, url = it.url, title = it.title, favorite = it.favorite)
            }
        }
        val mangaBackupCreator = mockk<MangaBackupCreator>()
        coEvery { mangaBackupCreator(any(), any()) } answers {
            firstArg<List<Manga>>().map {
                BackupManga(source = it.source, url = it.url, title = it.title, favorite = it.favorite)
            }
        }
        val preferenceBackupCreator = mockk<PreferenceBackupCreator>()
        every { preferenceBackupCreator.createApp(any()) } returns listOf(
            BackupPreference("theme", StringPreferenceValue("dark")),
        )
        every { preferenceBackupCreator.createSource(any()) } returns listOf(
            BackupSourcePreferences("src", listOf(BackupPreference("key", StringPreferenceValue("value")))),
        )
        val animeExtensionStoresBackupCreator = mockk<AnimeExtensionStoresBackupCreator>()
        coEvery { animeExtensionStoresBackupCreator() } returns emptyList()
        val mangaExtensionRepoBackupCreator = mockk<MangaExtensionRepoBackupCreator>()
        coEvery { mangaExtensionRepoBackupCreator() } returns emptyList()
        val customButtonBackupCreator = mockk<CustomButtonBackupCreator>()
        coEvery { customButtonBackupCreator() } returns emptyList()
        val animeSourcesBackupCreator = mockk<AnimeSourcesBackupCreator>()
        every { animeSourcesBackupCreator(any()) } returns emptyList()
        val mangaSourcesBackupCreator = mockk<MangaSourcesBackupCreator>()
        every { mangaSourcesBackupCreator(any()) } returns emptyList()
        val extensionsBackupCreator = mockk<ExtensionsBackupCreator>()
        every { extensionsBackupCreator() } returns emptyList()
        val savedSearchBackupCreator = mockk<SavedSearchBackupCreator>()
        coEvery { savedSearchBackupCreator() } returns listOf(
            BackupSavedSearch(name = "Saved", query = "q", filterList = "[]", source = 1L),
        )
        val feedBackupCreator = mockk<FeedBackupCreator>()
        coEvery { feedBackupCreator() } returns listOf(
            BackupFeed(
                source = 1L,
                global = true,
                savedSearch = BackupSavedSearch(name = "Saved", query = "q", filterList = "[]", source = 1L),
            ),
        )
        val backupPreferences = BackupPreferences(FakePreferenceStore())

        val creator = BackupCreator(
            context = context,
            isAutoBackup = isAutoBackup,
            parser = ProtoBuf.Default,
            getAnimeFavorites = getAnimeFavorites,
            getMangaFavorites = getMangaFavorites,
            backupPreferences = backupPreferences,
            mangaRepository = mangaRepository,
            animeRepository = animeRepository,
            animeCategoriesBackupCreator = animeCategoriesBackupCreator,
            mangaCategoriesBackupCreator = mangaCategoriesBackupCreator,
            animeBackupCreator = animeBackupCreator,
            mangaBackupCreator = mangaBackupCreator,
            preferenceBackupCreator = preferenceBackupCreator,
            animeExtensionStoresBackupCreator = animeExtensionStoresBackupCreator,
            mangaExtensionRepoBackupCreator = mangaExtensionRepoBackupCreator,
            customButtonBackupCreator = customButtonBackupCreator,
            animeSourcesBackupCreator = animeSourcesBackupCreator,
            mangaSourcesBackupCreator = mangaSourcesBackupCreator,
            extensionsBackupCreator = extensionsBackupCreator,
            savedSearchBackupCreator = savedSearchBackupCreator,
            feedBackupCreator = feedBackupCreator,
            backupFileValidator = validator,
            getUniFile = { _, _ -> if (isAutoBackup) dir else uniFile },
        )
        return CreatorFixture(
            creator = creator,
            context = context,
            uri = uri,
            fileUri = fileUri,
            uniFile = uniFile,
            dir = dir,
            outputFile = outputFile,
            validator = validator,
            backupPreferences = backupPreferences,
            animeCategoriesBackupCreator = animeCategoriesBackupCreator,
            mangaCategoriesBackupCreator = mangaCategoriesBackupCreator,
            mangaBackupCreator = mangaBackupCreator,
            animeBackupCreator = animeBackupCreator,
            preferenceBackupCreator = preferenceBackupCreator,
            animeExtensionStoresBackupCreator = animeExtensionStoresBackupCreator,
            mangaExtensionRepoBackupCreator = mangaExtensionRepoBackupCreator,
            customButtonBackupCreator = customButtonBackupCreator,
            animeSourcesBackupCreator = animeSourcesBackupCreator,
            mangaSourcesBackupCreator = mangaSourcesBackupCreator,
            extensionsBackupCreator = extensionsBackupCreator,
            savedSearchBackupCreator = savedSearchBackupCreator,
            feedBackupCreator = feedBackupCreator,
            getAnimeFavorites = getAnimeFavorites,
            getMangaFavorites = getMangaFavorites,
            mangaRepository = mangaRepository,
            animeRepository = animeRepository,
        )
    }
}
