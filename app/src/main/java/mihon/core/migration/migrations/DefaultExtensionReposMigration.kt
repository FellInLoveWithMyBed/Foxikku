// FOX --> default extension repos for a fresh setup
package mihon.core.migration.migrations

import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext
import mihon.domain.extension.anime.model.AnimeExtensionStore
import mihon.domain.extension.anime.repository.AnimeExtensionStoreRepository
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import java.net.URI

/**
 * Adds the default anime and manga extension repos once. It is an ALWAYS migration, because a
 * fresh install (old version code 0) runs only ALWAYS migrations. The saved flag stops it from
 * adding the repos again after the user removes them.
 *
 * A failing insert is logged and skipped, and the flag is still set, so the migration never
 * stops the migration chain or the app start.
 */
class DefaultExtensionReposMigration : Migration {
    override val version = Migration.ALWAYS

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val preferenceStore = migrationContext.get<PreferenceStore>() ?: return false
        val animeRepository = migrationContext.get<AnimeExtensionStoreRepository>() ?: return false
        val mangaRepository = migrationContext.get<MangaExtensionRepoRepository>() ?: return false

        val seeded = preferenceStore.getBoolean(Preference.appStateKey(SEEDED_KEY), false)
        return addDefaults(animeRepository, mangaRepository, seeded.get()) { seeded.set(true) }
    }

    /**
     * Adds each default repo that is not there yet. Each insert has its own try/catch, so one
     * failure does not stop the other repo or the app start. The flag is set even when an insert
     * fails, so a broken insert cannot loop on every start.
     */
    internal suspend fun addDefaults(
        animeRepository: AnimeExtensionStoreRepository,
        mangaRepository: MangaExtensionRepoRepository,
        alreadySeeded: Boolean,
        markSeeded: () -> Unit,
    ): Boolean {
        if (alreadySeeded) return false

        try {
            val animeUrls = animeRepository.getAll().map { it.indexUrl }
            if (animeUrls.none(::isDefaultAnimeRepo)) {
                animeRepository.upsert(DEFAULT_ANIME_STORE)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFailure("Failed to add the default anime extension repo", e)
        }

        try {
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFailure("Failed to add the default manga extension repo", e)
        }

        try {
            markSeeded()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFailure("Failed to save the default extension repos flag", e)
        }
        return true
    }

    private fun logFailure(message: String, error: Exception) {
        try {
            logcat(LogPriority.ERROR, error) { message }
        } catch (_: Throwable) {
            // Logging must never make the migration fail (and it is not mocked in unit tests).
        }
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

        /** True for any URL of the Yūzōnō anime repo on github.com or raw.githubusercontent.com. */
        fun isDefaultAnimeRepo(url: String): Boolean = isDefaultRepoUrl(url, "yuzono", "anime-repo")

        /** True for any URL of the Keiyoushi manga repo on github.com or raw.githubusercontent.com. */
        fun isDefaultMangaRepo(url: String): Boolean = isDefaultRepoUrl(url, "keiyoushi", "extensions")

        /**
         * Matches the host plus the first two path parts (owner/repo), not a substring, so a fork
         * or a mirror URL does not count as the default repo.
         */
        private fun isDefaultRepoUrl(url: String, owner: String, repo: String): Boolean {
            val uri = try {
                URI(url)
            } catch (_: Exception) {
                return false
            }
            val host = uri.host?.lowercase() ?: return false
            if (host != "github.com" && host != "raw.githubusercontent.com") return false
            val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            return segments.size >= 2 &&
                segments[0].equals(owner, ignoreCase = true) &&
                segments[1].equals(repo, ignoreCase = true)
        }
    }
}
// FOX <--
