package mihon.core.migration.migrations

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import mihon.core.migration.Migration
import mihon.domain.extension.anime.repository.AnimeExtensionStoreRepository
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import mihon.domain.extensionrepo.model.ExtensionRepo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class DefaultExtensionReposMigrationTest {

    @Test
    fun `runs on every version so a fresh install gets the defaults`() {
        assertEquals(Migration.ALWAYS, DefaultExtensionReposMigration().version)
    }

    @Test
    fun `anime store points at yuzono repo index`() {
        val store = DefaultExtensionReposMigration.DEFAULT_ANIME_STORE
        assertEquals("https://github.com/yuzono/anime-repo/raw/repo/index.pb", store.indexUrl)
        assertFalse(store.isLegacy)
        assertTrue(store.signingKey.isNotBlank())
        assertTrue(store.name.isNotBlank())
    }

    @Test
    fun `manga repo points at keiyoushi index pb`() {
        assertEquals(
            "https://github.com/keiyoushi/extensions/raw/repo/index.pb",
            DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_INDEX_URL,
        )
        assertEquals(
            DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_BASE_URL + "/index.pb",
            DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_INDEX_URL,
        )
        assertTrue(DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_SIGNING_KEY.isNotBlank())
    }

    @Test
    fun `duplicate check matches every form of the default repos`() {
        assertTrue(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json",
            ),
        )
        assertTrue(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://github.com/yuzono/anime-repo/raw/repo/index.pb",
            ),
        )
        assertTrue(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://raw.githubusercontent.com/yuzono/anime-repo/repo/repo.json",
            ),
        )
        assertFalse(DefaultExtensionReposMigration.isDefaultAnimeRepo("https://example.com/repo/index.min.json"))

        assertTrue(
            DefaultExtensionReposMigration.isDefaultMangaRepo(
                "https://github.com/keiyoushi/extensions/raw/repo",
            ),
        )
        assertTrue(
            DefaultExtensionReposMigration.isDefaultMangaRepo(
                "https://raw.githubusercontent.com/keiyoushi/extensions/repo",
            ),
        )
        assertFalse(DefaultExtensionReposMigration.isDefaultMangaRepo("https://example.com/repo"))
    }

    @Test
    fun `fork and mirror urls do not count as the default repos`() {
        assertFalse(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://github.com/forker/anime-repo/raw/repo/index.pb",
            ),
        )
        assertFalse(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://github.com/yuzono/anime-repo-fork/raw/repo/index.pb",
            ),
        )
        assertFalse(
            DefaultExtensionReposMigration.isDefaultAnimeRepo(
                "https://mirror.example.com/yuzono/anime-repo/repo/index.pb",
            ),
        )
        assertFalse(DefaultExtensionReposMigration.isDefaultMangaRepo("https://github.com/forker/extensions/raw/repo"))
        assertFalse(
            DefaultExtensionReposMigration.isDefaultMangaRepo("https://github.com/keiyoushi/extensions2/raw/repo"),
        )
        assertFalse(
            DefaultExtensionReposMigration.isDefaultMangaRepo(
                "https://raw.githubusercontent.com/someone/keiyoushi/extensions/repo",
            ),
        )
        assertFalse(DefaultExtensionReposMigration.isDefaultMangaRepo("not a url"))
    }

    @Test
    fun `failing manga insert is skipped, the flag is set and nothing repeats`() = runBlocking {
        val anime = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        val manga = mockk<MangaExtensionRepoRepository>(relaxed = true)
        coEvery { anime.getAll() } returns emptyList()
        coEvery { manga.getAll() } returns emptyList()
        coEvery { manga.insertRepo(any(), any(), any(), any(), any()) } throws
            IOException("UNIQUE constraint failed: extension_repos.signing_key_fingerprint")
        var seeded = false
        val migration = DefaultExtensionReposMigration()

        val result = migration.addDefaults(anime, manga, alreadySeeded = false) { seeded = true }

        assertTrue(result)
        assertTrue(seeded)
        coVerify(exactly = 1) { anime.upsert(DefaultExtensionReposMigration.DEFAULT_ANIME_STORE) }
        coVerify(exactly = 1) { manga.insertRepo(any(), any(), any(), any(), any()) }

        // Next start: the flag is set, so the broken insert does not run again.
        val second = migration.addDefaults(anime, manga, alreadySeeded = true) { error("must not run") }
        assertFalse(second)
        coVerify(exactly = 1) { manga.insertRepo(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { anime.upsert(any()) }
    }

    @Test
    fun `failing anime insert is skipped and the manga repo is still added`() = runBlocking {
        val anime = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        val manga = mockk<MangaExtensionRepoRepository>(relaxed = true)
        coEvery { anime.getAll() } returns emptyList()
        coEvery { manga.getAll() } returns emptyList()
        coEvery { anime.upsert(any()) } throws IOException("database is locked")
        var seeded = false
        val migration = DefaultExtensionReposMigration()

        val result = migration.addDefaults(anime, manga, alreadySeeded = false) { seeded = true }

        assertTrue(result)
        assertTrue(seeded)
        coVerify(exactly = 1) { anime.upsert(DefaultExtensionReposMigration.DEFAULT_ANIME_STORE) }
        coVerify(exactly = 1) { manga.insertRepo(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `an existing default repo is not added again`() = runBlocking {
        val existingManga = ExtensionRepo(
            baseUrl = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_BASE_URL,
            name = "Keiyoushi",
            shortName = "KEI",
            website = "https://keiyoushi.github.io",
            signingKeyFingerprint = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_SIGNING_KEY,
        )
        val anime = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        val manga = mockk<MangaExtensionRepoRepository>(relaxed = true)
        coEvery { anime.getAll() } returns emptyList()
        coEvery { manga.getAll() } returns listOf(existingManga)
        var seeded = false
        val migration = DefaultExtensionReposMigration()

        val result = migration.addDefaults(anime, manga, alreadySeeded = false) { seeded = true }

        assertTrue(result)
        assertTrue(seeded)
        coVerify(exactly = 0) { manga.insertRepo(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { anime.upsert(DefaultExtensionReposMigration.DEFAULT_ANIME_STORE) }
    }
}
