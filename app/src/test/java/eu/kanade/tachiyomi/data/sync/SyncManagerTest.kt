package eu.kanade.tachiyomi.data.sync

import android.content.Context
import data.ChaptersQueries
import data.MangasQueries
import dataanime.AnimesQueries
import dataanime.EpisodesQueries
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.sync.models.SyncSettings
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeHistory
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeTracking
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupEpisode
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.testutil.FakeAnimeDatabaseHandler
import eu.kanade.tachiyomi.data.testutil.FakeMangaDatabaseHandler
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.data.testutil.LocalHttpServer
import io.kotest.matchers.collections.shouldBeEmpty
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
import tachiyomi.core.common.preference.Preference
import tachiyomi.data.Database
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.mi.data.AnimeDatabase
import java.io.File

class SyncManagerTest {

    @Test
    fun `sync without a remote backup uploads the local backup and marks success`(@TempDir cacheDir: File) =
        withServer(webDavHandler()) { server ->
            val fixture = fixture(server, cacheDir, localBackup = localBackup())

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.lastBackupOptions() shouldBe BackupOptions()
            fixture.preferences.lastSyncTimestamp().get() shouldBeGreaterThan 50L
            verify(exactly = 1) { fixture.notifier.showSyncSuccess(null) }
            verify(exactly = 1) { fixture.mangasQueries.resetIsSyncing() }
            verify(exactly = 1) { fixture.chaptersQueries.resetIsSyncing() }
            verify(exactly = 1) { fixture.animesQueries.resetIsSyncing() }
            verify(exactly = 1) { fixture.episodesQueries.resetIsSyncing() }
            fixture.mangaHandler.awaitTransactions shouldBe listOf(true)
            fixture.animeHandler.awaitTransactions shouldBe listOf(true)
            fixture.progress shouldBe listOf(0.25f, 0.5f, 1f)
            val uploads = server.requests.filter { it.method == "PUT" }
            uploads.size shouldBe 1
            decode(uploads.single().body).backupManga.map { it.url } shouldBe listOf("local-manga")
        }

    @Test
    fun `sync with changed remote entries writes a restore file that follows the sync settings`(
        @TempDir cacheDir: File,
    ) = withServer(webDavHandler(remote = remoteBackup())) { server ->
        val settings = SyncSettings(
            categories = false,
            chapters = false,
            tracking = false,
            history = false,
            appSettings = false,
            extensionStores = false,
            customButtons = true,
            sourceSettings = true,
            privateSettings = false,
        )
        val fixture = fixture(server, cacheDir, localBackup = localBackup(), settings = settings) { manga, anime ->
            coEvery { manga.getMangaByUrlAndSourceId("same", 2L) } returns
                Manga.create().copy(id = 2L, favorite = true, version = 1L)
            coEvery { manga.getMangaByUrlAndSourceId("removed", 2L) } returns
                Manga.create().copy(id = 9L, favorite = true)
            coEvery { anime.getAnimeByUrlAndSourceId("same-anime", 3L) } returns
                Anime.create().copy(id = 4L, favorite = true, version = 1L)
        }

        fixture.manager.syncData { fixture.progress += it }

        fixture.restores.size shouldBe 1
        val (file, options) = fixture.restores.single()
        options shouldBe RestoreOptions(
            libraryEntries = true,
            categories = false,
            appSettings = false,
            extensionStores = false,
            customButtons = true,
            sourceSettings = true,
        )
        file.name shouldBe "foxikku_sync_data.proto"
        val restored = decode(file.readBytes())
        restored.backupManga.map { it.url } shouldBe listOf("remote-changed")
        restored.backupManga.single().chapters shouldBe emptyList()
        restored.backupManga.single().tracking shouldBe emptyList()
        restored.backupManga.single().history shouldBe emptyList()
        restored.backupAnime.map { it.url } shouldBe listOf("remote-anime")
        restored.backupAnime.single().episodes shouldBe emptyList()
        restored.backupAnime.single().tracking shouldBe emptyList()
        restored.backupAnime.single().history shouldBe emptyList()
        restored.backupSources shouldBe listOf(BackupSource(name = "Remote", sourceId = 2L))
        restored.backupPreferences shouldBe listOf(BackupPreference("theme", StringPreferenceValue("local")))
        restored.backupSourcePreferences shouldBe listOf(
            BackupSourcePreferences(
                sourceKey = "src",
                prefs = listOf(BackupPreference("keep", StringPreferenceValue("yes"))),
            ),
        )
        coVerify(exactly = 1) { fixture.mangaRepository.updateManga(MangaUpdate(id = 9L, favorite = false)) }
        verify(exactly = 0) { fixture.notifier.showSyncSuccess(any()) }
        fixture.preferences.lastSyncTimestamp().get() shouldBeGreaterThan 50L
        fixture.progress shouldBe listOf(0.25f, 0.5f, 1f)
        val uploads = server.requests.filter { it.method == "PUT" }
        uploads.size shouldBe 1
        decode(uploads.single().body).backupManga.map { it.url }.toSet() shouldBe
            setOf("local-manga", "remote-changed", "same", "removed")
    }

    @Test
    fun `sync with no changed favorites marks success and does not restore`(@TempDir cacheDir: File) =
        withServer(
            webDavHandler(
                remote = Backup(
                    backupManga = listOf(
                        BackupManga(source = 2L, url = "same", title = "Same", favorite = true, version = 1L),
                    ),
                    isLegacy = false,
                ),
            ),
        ) { server ->
            val fixture = fixture(server, cacheDir, localBackup = localBackup()) { manga, _ ->
                coEvery { manga.getMangaByUrlAndSourceId("same", 2L) } returns
                    Manga.create().copy(id = 2L, favorite = true, version = 1L)
            }

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.preferences.lastSyncTimestamp().get() shouldBeGreaterThan 50L
            verify(exactly = 1) { fixture.notifier.showSyncSuccess(null) }
            fixture.progress shouldBe listOf(0.25f, 0.5f, 1f)
        }

    @Test
    fun `first sync uploads the merged backup and does not restore`(@TempDir cacheDir: File) =
        withServer(webDavHandler(remote = remoteBackup())) { server ->
            val fixture = fixture(server, cacheDir, localBackup = localBackup(), lastSyncTimestamp = 0L)

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.preferences.lastSyncTimestamp().get() shouldBeGreaterThan 0L
            verify(exactly = 1) { fixture.notifier.showSyncSuccess(null) }
            fixture.progress shouldBe listOf(0.25f, 0.5f, 1f)
            decode(server.requests.filter { it.method == "PUT" }.single().body)
                .backupManga
                .map { it.url }
                .toSet() shouldBe setOf("local-manga", "remote-changed", "same", "removed")
        }

    @Test
    fun `sync with an empty remote and empty local backup shows an error`(@TempDir cacheDir: File) =
        withServer(webDavHandler(remote = Backup(isLegacy = false))) { server ->
            val fixture = fixture(
                server,
                cacheDir,
                localBackup = Backup(isLegacy = false),
                lastSyncTimestamp = 0L,
            )

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.preferences.lastSyncTimestamp().get() shouldBe 0L
            verify(exactly = 1) { fixture.notifier.showSyncError(null) }
        }

    @Test
    fun `sync with entries off and an empty remote library marks success`(@TempDir cacheDir: File) =
        withServer(webDavHandler(remote = Backup(isLegacy = false))) { server ->
            val fixture = fixture(
                server,
                cacheDir,
                localBackup = Backup(
                    backupPreferences = listOf(BackupPreference("theme", StringPreferenceValue("local"))),
                    isLegacy = false,
                ),
                lastSyncTimestamp = 0L,
                settings = SyncSettings(libraryEntries = false),
            )

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.preferences.lastSyncTimestamp().get() shouldBeGreaterThan 50L
            verify(exactly = 1) { fixture.notifier.showSyncSuccess(null) }
            verify(exactly = 0) { fixture.notifier.showSyncError(null) }
            fixture.progress shouldBe listOf(0.25f, 0.5f, 1f)
        }

    @Test
    fun `failed upload does not restore or update the timestamp`(@TempDir cacheDir: File) =
        withServer(webDavHandler(uploadCode = 500)) { server ->
            val fixture = fixture(server, cacheDir, localBackup = localBackup())

            fixture.manager.syncData { fixture.progress += it }

            fixture.restores.shouldBeEmpty()
            fixture.preferences.lastSyncTimestamp().get() shouldBe 50L
            verify(exactly = 1) { fixture.notifier.showSyncError(any()) }
            fixture.progress shouldBe listOf(0.25f)
        }

    @Test
    fun `sync waits for the previous restore before it reads or writes data`(@TempDir cacheDir: File) =
        withServer(webDavHandler()) { server ->
            val order = mutableListOf<String>()
            val fixture = fixture(
                server = server,
                cacheDir = cacheDir,
                localBackup = localBackup(),
                awaitRestore = { order += "awaitRestore" },
                onBackup = { order += "localBackup" },
            )

            fixture.manager.syncData { fixture.progress += it }

            order shouldBe listOf("awaitRestore", "localBackup")
        }

    private class SyncFixture(
        val manager: SyncManager,
        val preferences: SyncPreferences,
        val notifier: SyncNotifier,
        val mangaRepository: MangaRepository,
        val animeRepository: AnimeRepository,
        val mangaHandler: FakeMangaDatabaseHandler,
        val animeHandler: FakeAnimeDatabaseHandler,
        val mangasQueries: MangasQueries,
        val chaptersQueries: ChaptersQueries,
        val animesQueries: AnimesQueries,
        val episodesQueries: EpisodesQueries,
        val restores: MutableList<Pair<File, RestoreOptions>>,
        val progress: MutableList<Float>,
        val lastBackupOptions: () -> BackupOptions?,
    )

    private fun fixture(
        server: LocalHttpServer,
        cacheDir: File,
        localBackup: Backup,
        lastSyncTimestamp: Long = 50L,
        settings: SyncSettings = SyncSettings(),
        awaitRestore: suspend () -> Unit = {},
        onBackup: () -> Unit = {},
        stubs: (MangaRepository, AnimeRepository) -> Unit = { _, _ -> },
    ): SyncFixture {
        val preferences = SyncPreferences(FakePreferenceStore()).apply {
            syncService().set(SyncManager.SyncService.WEBDAV.value)
            webDavUrl().set("${server.url}/dav")
            webDavUsername().set("user")
            webDavPassword().set("secret")
            lastSyncTimestamp().set(lastSyncTimestamp)
            setSyncSettings(settings)
        }
        val mangaRepository = mockk<MangaRepository>(relaxed = true)
        val animeRepository = mockk<AnimeRepository>(relaxed = true)
        coEvery { mangaRepository.getMangaByUrlAndSourceId(any(), any()) } returns null
        coEvery { animeRepository.getAnimeByUrlAndSourceId(any(), any()) } returns null
        coEvery { mangaRepository.getMangaByUrlAndSourceId("local-manga", 1L) } returns
            Manga.create().copy(id = 1L, favorite = true, version = 1L)
        coEvery { mangaRepository.updateManga(any()) } returns true
        coEvery { animeRepository.updateAnime(any()) } returns true
        stubs(mangaRepository, animeRepository)

        val mangaDatabase = mockk<Database>(relaxed = true)
        val mangasQueries = mockk<MangasQueries>(relaxed = true)
        val chaptersQueries = mockk<ChaptersQueries>(relaxed = true)
        every { mangaDatabase.mangasQueries } returns mangasQueries
        every { mangaDatabase.chaptersQueries } returns chaptersQueries
        val animeDatabase = mockk<AnimeDatabase>(relaxed = true)
        val animesQueries = mockk<AnimesQueries>(relaxed = true)
        val episodesQueries = mockk<EpisodesQueries>(relaxed = true)
        every { animeDatabase.animesQueries } returns animesQueries
        every { animeDatabase.episodesQueries } returns episodesQueries

        val context = mockk<Context>(relaxed = true)
        every { context.cacheDir } returns cacheDir
        val notifier = mockk<SyncNotifier>(relaxed = true)
        val restores = mutableListOf<Pair<File, RestoreOptions>>()
        val progress = mutableListOf<Float>()
        var lastBackupOptions: BackupOptions? = null
        val mangaHandler = FakeMangaDatabaseHandler(mangaDatabase)
        val animeHandler = FakeAnimeDatabaseHandler(animeDatabase)
        val manager = SyncManager(
            context = context,
            syncPreferences = preferences,
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(mangaRepository),
            getAnimeByUrlAndSourceId = GetAnimeByUrlAndSourceId(animeRepository),
            mangaHandler = mangaHandler,
            animeHandler = animeHandler,
            mangaRepository = mangaRepository,
            animeRepository = animeRepository,
            notifier = notifier,
            protoBuf = ProtoBuf.Default,
            localBackupProvider = { options ->
                onBackup()
                lastBackupOptions = options
                localBackup
            },
            restoreStarter = { file, options -> restores += file to options },
            awaitRestore = awaitRestore,
        )
        return SyncFixture(
            manager = manager,
            preferences = preferences,
            notifier = notifier,
            mangaRepository = mangaRepository,
            animeRepository = animeRepository,
            mangaHandler = mangaHandler,
            animeHandler = animeHandler,
            mangasQueries = mangasQueries,
            chaptersQueries = chaptersQueries,
            animesQueries = animesQueries,
            episodesQueries = episodesQueries,
            restores = restores,
            progress = progress,
            lastBackupOptions = { lastBackupOptions },
        )
    }

    private fun webDavHandler(
        remote: Backup? = null,
        uploadCode: Int = 201,
    ): (LocalHttpServer.Request) -> LocalHttpServer.Response = { request ->
        when (request.method) {
            "MKCOL" -> LocalHttpServer.Response(201)

            "GET" -> if (remote == null) {
                LocalHttpServer.Response(404)
            } else {
                LocalHttpServer.Response(
                    code = 200,
                    headers = mapOf("ETag" to "\"e1\""),
                    body = encode(remote),
                )
            }

            "PUT" -> if (uploadCode == 201) {
                LocalHttpServer.Response(201, headers = mapOf("ETag" to "\"new\""))
            } else {
                LocalHttpServer.Response(uploadCode)
            }

            else -> LocalHttpServer.Response(405)
        }
    }

    private fun localBackup() = Backup(
        backupManga = listOf(
            BackupManga(source = 1L, url = "local-manga", title = "Local", favorite = true, version = 1L),
        ),
        backupPreferences = listOf(BackupPreference("theme", StringPreferenceValue("local"))),
        isLegacy = false,
    )

    private fun remoteBackup() = Backup(
        backupManga = listOf(
            BackupManga(
                source = 2L,
                url = "remote-changed",
                title = "Changed",
                favorite = true,
                version = 2L,
            ).apply {
                chapters = listOf(BackupChapter(url = "chapter", name = "Chapter"))
                tracking = listOf(BackupTracking(syncId = 1, libraryId = 2L))
                history = listOf(BackupHistory(url = "chapter", lastRead = 1L))
            },
            BackupManga(source = 2L, url = "same", title = "Same", favorite = true, version = 1L),
            BackupManga(source = 2L, url = "removed", title = "Removed", favorite = false),
        ),
        backupCategories = listOf(BackupCategory(name = "Remote category", order = 1, id = 3L)),
        backupSources = listOf(BackupSource(name = "Remote", sourceId = 2L)),
        backupPreferences = listOf(BackupPreference("theme", StringPreferenceValue("remote"))),
        backupSourcePreferences = listOf(
            BackupSourcePreferences(
                sourceKey = "src",
                prefs = listOf(
                    BackupPreference("keep", StringPreferenceValue("yes")),
                    BackupPreference(
                        Preference.privateKey("secret"),
                        StringPreferenceValue("remote-secret"),
                    ),
                ),
            ),
        ),
        isLegacy = false,
        backupAnime = listOf(
            BackupAnime(
                source = 3L,
                url = "remote-anime",
                title = "Remote anime",
                favorite = true,
                version = 2L,
            ).apply {
                episodes = listOf(BackupEpisode(url = "episode", name = "Episode"))
                tracking = listOf(BackupAnimeTracking(syncId = 1, libraryId = 2L))
                history = listOf(BackupAnimeHistory(url = "episode", lastRead = 1L))
            },
            BackupAnime(source = 3L, url = "same-anime", title = "Same anime", favorite = true, version = 1L),
        ),
        backupAnimeSources = listOf(BackupAnimeSource(name = "Anime", sourceId = 3L)),
    )

    private fun encode(backup: Backup): ByteArray = ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)

    private fun decode(bytes: ByteArray): Backup = ProtoBuf.Default.decodeFromByteArray(Backup.serializer(), bytes)

    private fun withServer(
        handler: (LocalHttpServer.Request) -> LocalHttpServer.Response,
        block: suspend (LocalHttpServer) -> Unit,
    ) {
        val server = LocalHttpServer(handler)
        try {
            runBlocking { block(server) }
        } finally {
            server.close()
        }
    }
}
