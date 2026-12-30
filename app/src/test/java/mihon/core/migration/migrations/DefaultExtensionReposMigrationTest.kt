package mihon.core.migration.migrations

import mihon.core.migration.Migration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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
}
