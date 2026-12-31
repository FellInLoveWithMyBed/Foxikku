package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import mihon.core.migration.migrations.DefaultExtensionReposMigration
import mihon.domain.extensionrepo.manga.interactor.GetMangaExtensionRepo
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import mihon.domain.extensionrepo.model.ExtensionRepo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import tachiyomi.data.handlers.manga.MangaDatabaseHandler

class MangaExtensionRepoRestorerTest {

    private val handler = mockk<MangaDatabaseHandler>(relaxed = true)
    private val keiyoushi = ExtensionRepo(
        baseUrl = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_BASE_URL,
        name = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_NAME,
        shortName = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_SHORT_NAME,
        website = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_WEBSITE,
        signingKeyFingerprint = DefaultExtensionReposMigration.DEFAULT_MANGA_REPO_SIGNING_KEY,
    )
    private val custom = ExtensionRepo(
        baseUrl = "https://repo.example",
        name = "Repo",
        shortName = null,
        website = "https://repo.example",
        signingKeyFingerprint = "other-key",
    )

    @Test
    fun `same repo url and fingerprint is skipped without an error`(): Unit = runBlocking {
        val repo = FakeRepoRepository(mutableListOf(keiyoushi, custom))
        val restorer = MangaExtensionRepoRestorer(handler, GetMangaExtensionRepo(repo), repo)

        restorer(
            BackupExtensionRepos(
                baseUrl = keiyoushi.baseUrl,
                name = keiyoushi.name,
                shortName = keiyoushi.shortName,
                website = keiyoushi.website,
                signingKeyFingerprint = keiyoushi.signingKeyFingerprint,
            ),
        )

        assertEquals(listOf(keiyoushi, custom), repo.repos)
        coVerify(exactly = 0) { handler.await<Unit>(any(), any()) }
    }

    @Test
    fun `same repo url with another fingerprint is still an error`() {
        val repo = FakeRepoRepository(mutableListOf(keiyoushi))
        val restorer = MangaExtensionRepoRestorer(handler, GetMangaExtensionRepo(repo), repo)

        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                restorer(
                    BackupExtensionRepos(
                        baseUrl = keiyoushi.baseUrl,
                        name = keiyoushi.name,
                        shortName = keiyoushi.shortName,
                        website = keiyoushi.website,
                        signingKeyFingerprint = "another-key",
                    ),
                )
            }
        }
    }

    @Test
    fun `cleanup removes the seeded default repo when the backup has none`(): Unit = runBlocking {
        val repo = FakeRepoRepository(mutableListOf(keiyoushi, custom))
        val restorer = MangaExtensionRepoRestorer(handler, GetMangaExtensionRepo(repo), repo)

        restorer.removeDefaultReposMissingFrom(listOf(custom.baseUrl))

        assertEquals(listOf(custom), repo.repos)
    }

    @Test
    fun `cleanup keeps the default repo when the backup has no extension stores`(): Unit = runBlocking {
        val repo = FakeRepoRepository(mutableListOf(keiyoushi, custom))
        val restorer = MangaExtensionRepoRestorer(handler, GetMangaExtensionRepo(repo), repo)

        restorer.removeDefaultReposMissingFrom(emptyList())

        assertEquals(listOf(keiyoushi, custom), repo.repos)
    }

    @Test
    fun `cleanup keeps the default repo when the backup has it in another url form`(): Unit = runBlocking {
        val repo = FakeRepoRepository(mutableListOf(keiyoushi, custom))
        val restorer = MangaExtensionRepoRestorer(handler, GetMangaExtensionRepo(repo), repo)

        restorer.removeDefaultReposMissingFrom(
            listOf("https://raw.githubusercontent.com/keiyoushi/extensions/repo"),
        )

        assertEquals(listOf(keiyoushi, custom), repo.repos)
    }

    private class FakeRepoRepository(
        val repos: MutableList<ExtensionRepo> = mutableListOf(),
    ) : MangaExtensionRepoRepository {
        override fun subscribeAll(): Flow<List<ExtensionRepo>> = flowOf(repos.toList())

        override suspend fun getAll(): List<ExtensionRepo> = repos.toList()

        override suspend fun getRepo(baseUrl: String): ExtensionRepo? = repos.find { it.baseUrl == baseUrl }

        override suspend fun getRepoBySigningKeyFingerprint(fingerprint: String): ExtensionRepo? =
            repos.find { it.signingKeyFingerprint == fingerprint }

        override fun getCount(): Flow<Int> = flowOf(repos.size)

        override suspend fun insertRepo(
            baseUrl: String,
            name: String,
            shortName: String?,
            website: String,
            signingKeyFingerprint: String,
        ) {
            repos.add(ExtensionRepo(baseUrl, name, shortName, website, signingKeyFingerprint))
        }

        override suspend fun upsertRepo(
            baseUrl: String,
            name: String,
            shortName: String?,
            website: String,
            signingKeyFingerprint: String,
        ) {
            repos.removeAll { it.baseUrl == baseUrl }
            repos.add(ExtensionRepo(baseUrl, name, shortName, website, signingKeyFingerprint))
        }

        override suspend fun replaceRepo(newRepo: ExtensionRepo) {
            repos.removeAll { it.signingKeyFingerprint == newRepo.signingKeyFingerprint }
            repos.add(newRepo)
        }

        override suspend fun deleteRepo(baseUrl: String) {
            repos.removeAll { it.baseUrl == baseUrl }
        }
    }
}
