package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.manga.model.MangaSourceWithCount
import tachiyomi.domain.source.manga.model.Source
import tachiyomi.domain.source.manga.repository.MangaSourceRepository
import tachiyomi.domain.source.manga.repository.SourcePagingSourceType

class SourceCategoriesTest {

    private val preferences = SourcePreferences(FakePreferenceStore())

    @Test
    fun `create rejects blank and separator names and keeps manga and anime apart`() {
        val create = CreateSourceCategory(preferences)

        create.await(" ") shouldBe CreateSourceCategory.Result.InvalidName
        create.await("Reading|Later") shouldBe CreateSourceCategory.Result.InvalidName
        create.await("Reading") shouldBe CreateSourceCategory.Result.Success
        create.await("AnimeOnly", isAnime = true) shouldBe CreateSourceCategory.Result.Success

        preferences.sourcesTabCategories().get() shouldBe setOf("Reading")
        preferences.sourcesTabAnimeCategories().get() shouldBe setOf("AnimeOnly")
    }

    @Test
    fun `set replaces the category of one source and does not mix source ids that start the same`() {
        val set = SetSourceCategory(preferences)

        set.await(1L, "Reading")
        set.await(12L, "Later")
        set.await(1L, "Later")

        preferences.sourcesTabSourcesInCategories().get() shouldBe setOf("12|Later", "1|Later")

        set.await(1L, null)

        preferences.sourcesTabSourcesInCategories().get() shouldBe setOf("12|Later")
    }

    @Test
    fun `set with a blank category resets the source and anime categories are separate`() {
        val set = SetSourceCategory(preferences)

        set.await(1L, "Reading")
        set.await(1L, " ")
        set.await(3L, "Anime Cat", isAnime = true)

        preferences.sourcesTabSourcesInCategories().get() shouldBe emptySet()
        preferences.sourcesTabAnimeSourcesInCategories().get() shouldBe setOf("3|Anime Cat")
    }

    @Test
    fun `rename moves the category and the sources in it`() {
        val create = CreateSourceCategory(preferences)
        val set = SetSourceCategory(preferences)
        create.await("Old")
        create.await("Other")
        set.await(1L, "Old")
        set.await(2L, "Other")

        val result = RenameSourceCategory(preferences, create).await("Old", "New")

        result shouldBe CreateSourceCategory.Result.Success
        preferences.sourcesTabCategories().get() shouldBe setOf("New", "Other")
        preferences.sourcesTabSourcesInCategories().get() shouldBe setOf("1|New", "2|Other")
    }

    @Test
    fun `rename with an invalid name changes nothing`() {
        val create = CreateSourceCategory(preferences)
        val set = SetSourceCategory(preferences)
        create.await("Old")
        set.await(1L, "Old")

        val result = RenameSourceCategory(preferences, create).await("Old", "New|Name")

        result shouldBe CreateSourceCategory.Result.InvalidName
        preferences.sourcesTabCategories().get() shouldBe setOf("Old")
        preferences.sourcesTabSourcesInCategories().get() shouldBe setOf("1|Old")
    }

    @Test
    fun `delete removes the category and the sources in it`() {
        val create = CreateSourceCategory(preferences)
        val set = SetSourceCategory(preferences)
        create.await("Reading")
        create.await("Keep")
        create.await("AnimeCat", isAnime = true)
        set.await(1L, "Reading")
        set.await(2L, "Keep")
        set.await(5L, "AnimeCat", isAnime = true)

        DeleteSourceCategory(preferences).await("Reading")

        preferences.sourcesTabCategories().get() shouldBe setOf("Keep")
        preferences.sourcesTabSourcesInCategories().get() shouldBe setOf("2|Keep")
        preferences.sourcesTabAnimeCategories().get() shouldBe setOf("AnimeCat")
        preferences.sourcesTabAnimeSourcesInCategories().get() shouldBe setOf("5|AnimeCat")
    }

    @Test
    fun `subscribe returns the categories sorted without case`(): Unit = runBlocking {
        preferences.sourcesTabCategories().set(setOf("banana", "Apple", "cherry"))
        preferences.sourcesTabAnimeCategories().set(setOf("Zeta", "alpha"))

        GetSourceCategories(preferences).subscribe().first() shouldBe
            listOf("Apple", "banana", "cherry")
        GetSourceCategories(preferences).subscribe(isAnime = true).first() shouldBe
            listOf("alpha", "Zeta")
    }

    @Test
    fun `enabled manga sources show and update their category`(): Unit = runBlocking {
        val sourcePreferences = SourcePreferences(FakePreferenceStore())
        sourcePreferences.enabledLanguages().set(setOf("en"))
        val repository = FakeMangaSourceRepository(
            MutableStateFlow(
                listOf(
                    Source(
                        id = 1L,
                        lang = "en",
                        name = "Alpha",
                        supportsLatest = true,
                        isStub = false,
                    ),
                ),
            ),
        )
        val getEnabledSources = GetEnabledMangaSources(repository, sourcePreferences)

        val initial = withTimeout(2_000) { getEnabledSources.subscribe().first() }
        initial.single().category shouldBe null

        SetSourceCategory(sourcePreferences).await(1L, "Read later")

        val withCategory = withTimeout(2_000) {
            getEnabledSources.subscribe().first { it.single().category == "Read later" }
        }
        withCategory.single().category shouldBe "Read later"

        SetSourceCategory(sourcePreferences).await(1L, null)
        withTimeout(2_000) {
            getEnabledSources.subscribe().first { it.single().category == null }
        }

        sourcePreferences.disabledMangaSources().set(setOf("1"))
        withTimeout(2_000) {
            getEnabledSources.subscribe().first { it.isEmpty() }
        } shouldBe emptyList()
    }

    private class FakeMangaSourceRepository(
        private val sources: MutableStateFlow<List<Source>>,
    ) : MangaSourceRepository {

        override fun getMangaSources(): Flow<List<Source>> = sources

        override fun getOnlineMangaSources(): Flow<List<Source>> = error("Not used")

        override fun getMangaSourcesWithFavoriteCount(): Flow<List<Pair<Source, Long>>> = error("Not used")

        override fun getMangaSourcesWithNonLibraryManga(): Flow<List<MangaSourceWithCount>> = error("Not used")

        override fun searchManga(
            sourceId: Long,
            query: String,
            filterList: FilterList,
        ): SourcePagingSourceType = error("Not used")

        override fun getPopularManga(sourceId: Long): SourcePagingSourceType = error("Not used")

        override fun getLatestManga(sourceId: Long): SourcePagingSourceType = error("Not used")
    }
}
