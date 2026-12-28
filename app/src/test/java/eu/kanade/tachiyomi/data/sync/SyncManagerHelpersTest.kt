package eu.kanade.tachiyomi.data.sync

import eu.kanade.domain.sync.models.SyncSettings
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeHistory
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeTracking
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupEpisode
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository

class SyncManagerHelpersTest {

    @Test
    fun `withoutPrivate keeps private preferences only when this device syncs them`() {
        val preferences = listOf(
            BackupPreference("theme", StringPreferenceValue("dark")),
            BackupPreference(
                Preference.privateKey("connection_webdav_password"),
                StringPreferenceValue("dav-pass"),
            ),
        )

        preferences.withoutPrivate(privateSettings = false) shouldBe listOf(
            BackupPreference("theme", StringPreferenceValue("dark")),
        )
        preferences.withoutPrivate(privateSettings = true) shouldBe preferences
    }

    @Test
    fun `dropPartsNotSynced clears manga parts that this device does not sync`() {
        val manga = BackupManga(
            source = 1L,
            url = "manga",
            chapters = listOf(backupChapterStub),
            tracking = listOf(BackupTracking(syncId = 1, libraryId = 2L)),
            history = listOf(BackupHistory(url = "chapter", lastRead = 1L)),
        )

        manga.dropPartsNotSynced(
            SyncSettings(chapters = false, tracking = false, history = false),
        )

        manga.chapters shouldBe emptyList()
        manga.tracking shouldBe emptyList()
        manga.history shouldBe emptyList()
    }

    @Test
    fun `dropPartsNotSynced keeps manga parts that this device syncs`() {
        val manga = BackupManga(
            source = 1L,
            url = "manga",
            chapters = listOf(backupChapterStub),
            tracking = listOf(BackupTracking(syncId = 1, libraryId = 2L)),
            history = listOf(BackupHistory(url = "chapter", lastRead = 1L)),
        )
        val settings = SyncSettings(chapters = true, tracking = false, history = true)

        manga.dropPartsNotSynced(settings)

        manga.chapters shouldBe listOf(backupChapterStub)
        manga.tracking shouldBe emptyList()
        manga.history shouldBe listOf(BackupHistory(url = "chapter", lastRead = 1L))
    }

    @Test
    fun `dropPartsNotSynced clears anime parts that this device does not sync`() {
        val anime = backupAnime()
        anime.dropPartsNotSynced(SyncSettings(chapters = false, tracking = false, history = false))

        anime.episodes shouldBe emptyList()
        anime.tracking shouldBe emptyList()
        anime.history shouldBe emptyList()
    }

    @Test
    fun `dropPartsNotSynced keeps anime parts that this device syncs`() {
        val anime = backupAnime()

        anime.dropPartsNotSynced(SyncSettings())

        anime.episodes shouldBe listOf(backupEpisodeStub)
        anime.tracking shouldBe listOf(BackupAnimeTracking(syncId = 1, libraryId = 2L))
        anime.history shouldBe listOf(BackupAnimeHistory(url = "episode", lastRead = 1L))
    }

    @Test
    fun `toRestoreOptions copies the restore flags from the sync settings`() {
        val settings = SyncSettings(
            libraryEntries = false,
            categories = true,
            chapters = false,
            tracking = false,
            history = false,
            readEntries = false,
            appSettings = true,
            extensionStores = false,
            customButtons = true,
            sourceSettings = false,
            privateSettings = true,
        )

        settings.toRestoreOptions() shouldBe RestoreOptions(
            libraryEntries = false,
            categories = true,
            appSettings = true,
            extensionStores = false,
            customButtons = true,
            sourceSettings = false,
        )
    }

    @Test
    fun `removeFromLocalLibrary unfavorites remote removals that are still favorites here`(): Unit = runBlocking {
        val mangaRepository = mockk<MangaRepository>(relaxed = true)
        val animeRepository = mockk<AnimeRepository>(relaxed = true)
        coEvery { mangaRepository.getMangaByUrlAndSourceId("keep", 1L) } returns
            Manga.create().copy(id = 5L, favorite = true)
        coEvery { mangaRepository.getMangaByUrlAndSourceId("already", 1L) } returns
            Manga.create().copy(id = 6L, favorite = false)
        coEvery { mangaRepository.getMangaByUrlAndSourceId("missing", 1L) } returns null
        coEvery { mangaRepository.updateManga(any()) } returns true
        coEvery { animeRepository.getAnimeByUrlAndSourceId("akeep", 2L) } returns
            Anime.create().copy(id = 8L, favorite = true)
        coEvery { animeRepository.getAnimeByUrlAndSourceId("amissing", 2L) } returns null
        coEvery { animeRepository.updateAnime(any()) } returns true

        removeFromLocalLibrary(
            nonFavoriteManga = listOf(
                BackupManga(source = 1L, url = "keep", favorite = false),
                BackupManga(source = 1L, url = "already", favorite = false),
                BackupManga(source = 1L, url = "missing", favorite = false),
            ),
            nonFavoriteAnime = listOf(
                BackupAnime(source = 2L, url = "akeep").apply { favorite = false },
                BackupAnime(source = 2L, url = "amissing").apply { favorite = false },
            ),
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(mangaRepository),
            getAnimeByUrlAndSourceId = GetAnimeByUrlAndSourceId(animeRepository),
            mangaRepository = mangaRepository,
            animeRepository = animeRepository,
        )

        coVerify(exactly = 1) { mangaRepository.updateManga(MangaUpdate(id = 5L, favorite = false)) }
        coVerify(exactly = 1) { animeRepository.updateAnime(AnimeUpdate(id = 8L, favorite = false)) }
    }

    private fun backupAnime() = BackupAnime(source = 2L, url = "anime").apply {
        episodes = listOf(backupEpisodeStub)
        tracking = listOf(BackupAnimeTracking(syncId = 1, libraryId = 2L))
        history = listOf(BackupAnimeHistory(url = "episode", lastRead = 1L))
    }

    private val backupEpisodeStub = BackupEpisode(url = "episode", name = "Episode")
    private val backupChapterStub = BackupChapter(url = "chapter", name = "Chapter")
}
