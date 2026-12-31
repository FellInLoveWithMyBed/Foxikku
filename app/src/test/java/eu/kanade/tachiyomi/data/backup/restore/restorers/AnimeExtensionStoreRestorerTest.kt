package eu.kanade.tachiyomi.data.backup.restore.restorers

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import mihon.core.migration.migrations.DefaultExtensionReposMigration
import mihon.domain.extension.anime.model.AnimeExtensionStore
import mihon.domain.extension.anime.repository.AnimeExtensionStoreRepository
import org.junit.jupiter.api.Test
import tachiyomi.mi.data.AnimeDatabase

class AnimeExtensionStoreRestorerTest {

    private val database = mockk<AnimeDatabase>(relaxed = true)
    private val defaultStore = DefaultExtensionReposMigration.DEFAULT_ANIME_STORE
    private val customStore = AnimeExtensionStore(
        indexUrl = "https://store.example/index.pb",
        name = "Store",
        badgeLabel = "S",
        signingKey = "key",
        contact = AnimeExtensionStore.Contact(
            website = "https://store.example",
            discord = null,
        ),
        isLegacy = false,
        extensionListUrl = null,
    )

    @Test
    fun `cleanup removes the seeded default store when the backup has none`(): Unit = runBlocking {
        val repo = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        coEvery { repo.getAll() } returns listOf(defaultStore, customStore)
        val restorer = AnimeExtensionStoreRestorer(database, repo)

        restorer.removeDefaultStoresMissingFrom(listOf(customStore.indexUrl))

        coVerify(exactly = 1) { repo.remove(defaultStore.indexUrl) }
        coVerify(exactly = 0) { repo.remove(customStore.indexUrl) }
    }

    @Test
    fun `cleanup keeps the default store when the backup has no extension stores`(): Unit = runBlocking {
        val repo = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        coEvery { repo.getAll() } returns listOf(defaultStore, customStore)
        val restorer = AnimeExtensionStoreRestorer(database, repo)

        restorer.removeDefaultStoresMissingFrom(emptyList())

        coVerify(exactly = 0) { repo.remove(any()) }
    }

    @Test
    fun `cleanup keeps the default store when the backup has it in another url form`(): Unit = runBlocking {
        val repo = mockk<AnimeExtensionStoreRepository>(relaxed = true)
        coEvery { repo.getAll() } returns listOf(defaultStore, customStore)
        val restorer = AnimeExtensionStoreRestorer(database, repo)

        restorer.removeDefaultStoresMissingFrom(
            listOf("https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json"),
        )

        coVerify(exactly = 0) { repo.remove(any()) }
    }
}
