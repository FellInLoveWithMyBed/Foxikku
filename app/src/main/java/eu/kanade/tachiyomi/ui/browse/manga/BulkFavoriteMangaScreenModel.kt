// FOX -->
// Bulk favourite for manga, ported from Komikku. The shared logic is in BulkFavoriteScreenModel.
package eu.kanade.tachiyomi.ui.browse.manga

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import kotlinx.coroutines.flow.firstOrNull
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BulkFavoriteMangaScreenModel(
    initialState: BulkFavoriteScreenModel.State<Manga> = BulkFavoriteScreenModel.State(),
    private val sourceManager: MangaSourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga = Injekt.get(),
    private val getMangaCategories: GetMangaCategories = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags = Injekt.get(),
    private val addTracks: AddMangaTracks = Injekt.get(),
) : BulkFavoriteScreenModel<Manga>(initialState) {

    override fun idOf(entry: Manga) = entry.id

    override fun isInLibrary(entry: Manga) = entry.favorite

    override fun defaultCategoryId() = libraryPreferences.defaultMangaCategory().get()

    override suspend fun userCategories(): List<Category> {
        return getMangaCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    override suspend fun categoriesOf(entryId: Long): List<Category> = getMangaCategories.await(entryId)

    override suspend fun setCategoriesOf(entryId: Long, categoryIds: List<Long>) {
        setMangaCategories.await(mangaId = entryId, categoryIds = categoryIds)
    }

    override suspend fun duplicateOf(entry: Manga): Manga? = getDuplicateLibraryManga.await(entry).getOrNull(0)

    override suspend fun addToLibrary(entry: Manga) {
        val source = sourceManager.getOrStub(entry.source)
        setMangaDefaultChapterFlags.await(entry)
        addTracks.bindEnhancedTrackers(entry, source)
        updateManga.awaitUpdateFavorite(entry.id, true)
    }
}
// FOX <--
