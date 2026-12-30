// FOX --> default extension repos for a fresh setup
package mihon.core.migration.migrations

import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext
import mihon.domain.extension.anime.model.AnimeExtensionStore
import mihon.domain.extension.anime.repository.AnimeExtensionStoreRepository
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Adds the default anime and manga extension repos once. It is an ALWAYS migration, because a
 * fresh install (old version code 0) runs only ALWAYS migrations. The saved flag stops it from
 * adding the repos again after the user removes them.
 */
class DefaultExtensionReposMigration : Migration {
    override val version = Migration.ALWAYS

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val preferenceStore = migrationContext.get<PreferenceStore>() ?: return false
        val animeRepository = migrationContext.get<AnimeExtensionStoreRepository>() ?: return false
        val mangaRepository = migrationContext.get<MangaExtensionRepoRepository>() ?: return false

        val seeded = preferenceStore.getBoolean(Preference.appStateKey(SEEDED_KEY), false)
        if (seeded.get()) return false

        val animeUrls = animeRepository.getAll().map { it.indexUrl }
        if (animeUrls.none(::isDefaultAnimeRepo)) {
            animeRepository.upsert(DEFAULT_ANIME_STORE)
        }

        val mangaUrls = mangaRepository.getAll().map { it.baseUrl }
        if (mangaUrls.none(::isDefaultMangaRepo)) {
            mangaRepository.insertRepo(
                baseUrl = DEFAULT_MANGA_REPO_BASE_URL,
                name = DEFAULT_MANGA_REPO_NAME,
                shortName = DEFAULT_MANGA_REPO_SHORT_NAME,
                website = DEFAULT_MANGA_REPO_WEBSITE,
                signingKeyFingerprint = DEFAULT_MANGA_REPO_SIGNING_KEY,
            )
        }

        seeded.set(true)
        return true
    }

    companion object {
        private const val SEEDED_KEY = "default_extension_repos_added"

        // The anime repo index.min.json points to repo.json, and repo.json points to this index.pb.
        const val DEFAULT_ANIME_REPO_INDEX_URL =
            "https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json"
        const val DEFAULT_ANIME_STORE_INDEX_URL = "https://github.com/yuzono/anime-repo/raw/repo/index.pb"
        const val DEFAULT_ANIME_STORE_NAME = "Yūzōnō"
        const val DEFAULT_ANIME_STORE_BADGE = "Yū"
        const val DEFAULT_ANIME_STORE_WEBSITE = "https://yuzono.github.io"
        const val DEFAULT_ANIME_STORE_SIGNING_KEY =
            "cbec121aa82ebb02aaa73806992e0368a97d47b5451ed6524816d03084c45905"

        const val DEFAULT_MANGA_REPO_INDEX_URL = "https://github.com/keiyoushi/extensions/raw/repo/index.pb"
        const val DEFAULT_MANGA_REPO_BASE_URL = "https://github.com/keiyoushi/extensions/raw/repo"
        const val DEFAULT_MANGA_REPO_NAME = "Keiyoushi"
        const val DEFAULT_MANGA_REPO_SHORT_NAME = "KEI"
        const val DEFAULT_MANGA_REPO_WEBSITE = "https://keiyoushi.github.io"
        const val DEFAULT_MANGA_REPO_SIGNING_KEY =
            "9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2"

        val DEFAULT_ANIME_STORE = AnimeExtensionStore(
            indexUrl = DEFAULT_ANIME_STORE_INDEX_URL,
            name = DEFAULT_ANIME_STORE_NAME,
            badgeLabel = DEFAULT_ANIME_STORE_BADGE,
            signingKey = DEFAULT_ANIME_STORE_SIGNING_KEY,
            contact = AnimeExtensionStore.Contact(
                website = DEFAULT_ANIME_STORE_WEBSITE,
                discord = null,
            ),
            isLegacy = false,
            extensionListUrl = null,
        )

        /** True for any URL of the Yūzōnō anime repo: index.min.json, repo.json or index.pb, on any host. */
        fun isDefaultAnimeRepo(url: String): Boolean = url.contains("yuzono/anime-repo", ignoreCase = true)

        /** True for any URL of the Keiyoushi manga repo, on github.com or raw.githubusercontent.com. */
        fun isDefaultMangaRepo(url: String): Boolean = url.contains("keiyoushi/extensions", ignoreCase = true)
    }
}
// FOX <--
