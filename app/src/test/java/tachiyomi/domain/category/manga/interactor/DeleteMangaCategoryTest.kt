package tachiyomi.domain.category.manga.interactor

import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.manga.repository.MangaCategoryRepository
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.CategoryUpdate
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences

class DeleteMangaCategoryTest {

    private val store = FakePreferenceStore()
    private val libraryPreferences = LibraryPreferences(store)
    private val downloadPreferences = DownloadPreferences(store)
    private val repository = FakeCategoryRepository(
        listOf(
            Category(id = 0, name = "", order = -1, flags = 0, hidden = false),
            Category(id = 1, name = "Reading", order = 0, flags = 0, hidden = false),
            Category(id = 2, name = "Later", order = 1, flags = 0, hidden = false),
        ),
    )
    private val deleteMangaCategory = DeleteMangaCategory(repository, libraryPreferences, downloadPreferences)

    @Test
    fun `deleting a category removes it from both manga update lists`(): Unit = runBlocking {
        libraryPreferences.mangaUpdateCategories().set(setOf("1", "2"))
        libraryPreferences.mangaUpdateCategoriesExclude().set(setOf("2"))

        deleteMangaCategory.await(2L)

        libraryPreferences.mangaUpdateCategories().get() shouldBe setOf("1")
        libraryPreferences.mangaUpdateCategoriesExclude().get() shouldBe emptySet()
    }

    @Test
    fun `deleting a category removes it from the download preferences`(): Unit = runBlocking {
        downloadPreferences.removeExcludeCategories().set(setOf("2"))
        downloadPreferences.downloadNewChapterCategories().set(setOf("2"))
        downloadPreferences.downloadNewChapterCategoriesExclude().set(setOf("1", "2"))

        deleteMangaCategory.await(2L)

        downloadPreferences.removeExcludeCategories().get() shouldBe emptySet()
        downloadPreferences.downloadNewChapterCategories().get() shouldBe emptySet()
        downloadPreferences.downloadNewChapterCategoriesExclude().get() shouldBe setOf("1")
    }

    @Test
    fun `deleting the default category clears the default category choice`(): Unit = runBlocking {
        libraryPreferences.defaultMangaCategory().set(2)

        deleteMangaCategory.await(2L)

        libraryPreferences.defaultMangaCategory().get() shouldBe -1
    }

    @Test
    fun `deleting a category keeps the remaining categories in order`(): Unit = runBlocking {
        deleteMangaCategory.await(1L)

        repository.deletedIds shouldBe listOf(1L)
        repository.categories.map { it.id to it.order } shouldBe listOf(0L to 0L, 2L to 1L)
    }

    private class FakeCategoryRepository(categories: List<Category>) : MangaCategoryRepository {

        var categories: List<Category> = categories
        val deletedIds = mutableListOf<Long>()

        override suspend fun getMangaCategory(id: Long): Category? = categories.find { it.id == id }

        override suspend fun getAllMangaCategories(): List<Category> = categories

        override suspend fun getAllVisibleMangaCategories(): List<Category> = categories.filterNot { it.hidden }

        override fun getAllMangaCategoriesAsFlow(): Flow<List<Category>> = flowOf(categories)

        override fun getAllVisibleMangaCategoriesAsFlow(): Flow<List<Category>> = flowOf(categories)

        override suspend fun getCategoriesByMangaId(mangaId: Long): List<Category> = emptyList()

        override suspend fun getVisibleCategoriesByMangaId(mangaId: Long): List<Category> = emptyList()

        override fun getCategoriesByMangaIdAsFlow(mangaId: Long): Flow<List<Category>> = flowOf(emptyList())

        override fun getVisibleCategoriesByMangaIdAsFlow(mangaId: Long): Flow<List<Category>> = flowOf(emptyList())

        override suspend fun insertMangaCategory(category: Category) {
            categories = categories + category
        }

        override suspend fun updatePartialMangaCategory(update: CategoryUpdate) {
            categories = categories.map { category ->
                if (category.id != update.id) {
                    category
                } else {
                    category.copy(
                        name = update.name ?: category.name,
                        order = update.order ?: category.order,
                        flags = update.flags ?: category.flags,
                        hidden = update.hidden ?: category.hidden,
                    )
                }
            }
        }

        override suspend fun updatePartialMangaCategories(updates: List<CategoryUpdate>) {
            updates.forEach { updatePartialMangaCategory(it) }
        }

        override suspend fun updateAllMangaCategoryFlags(flags: Long?) {
            categories = categories.map { if (flags == null) it else it.copy(flags = flags) }
        }

        override suspend fun deleteMangaCategory(categoryId: Long) {
            deletedIds += categoryId
            categories = categories.filterNot { it.id == categoryId }
        }
    }
}
