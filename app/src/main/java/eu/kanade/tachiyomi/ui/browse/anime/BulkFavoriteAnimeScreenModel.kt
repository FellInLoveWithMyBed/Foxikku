// FOX -->
// Bulk favourite for anime, ported from Komikku. The shared logic is in BulkFavoriteScreenModel.
package eu.kanade.tachiyomi.ui.browse.anime

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import kotlinx.coroutines.flow.firstOrNull
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetDuplicateLibraryAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BulkFavoriteAnimeScreenModel(
    initialState: BulkFavoriteScreenModel.State<Anime> = BulkFavoriteScreenModel.State(),
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getDuplicateLibraryAnime: GetDuplicateLibraryAnime = Injekt.get(),
    private val getAnimeCategories: GetAnimeCategories = Injekt.get(),
    private val setAnimeCategories: SetAnimeCategories = Injekt.get(),
    private val updateAnime: UpdateAnime = Injekt.get(),
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags = Injekt.get(),
    private val addTracks: AddAnimeTracks = Injekt.get(),
) : BulkFavoriteScreenModel<Anime>(initialState) {

    override fun idOf(entry: Anime) = entry.id

    override fun isInLibrary(entry: Anime) = entry.favorite

    override fun defaultCategoryId() = libraryPreferences.defaultAnimeCategory().get()

    override suspend fun userCategories(): List<Category> {
        return getAnimeCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    override suspend fun categoriesOf(entryId: Long): List<Category> = getAnimeCategories.await(entryId)

    override suspend fun setCategoriesOf(entryId: Long, categoryIds: List<Long>) {
        setAnimeCategories.await(animeId = entryId, categoryIds = categoryIds)
    }

    override suspend fun duplicateOf(entry: Anime): Anime? = getDuplicateLibraryAnime.await(entry).getOrNull(0)

    override suspend fun addToLibrary(entry: Anime) {
        val source = sourceManager.getOrStub(entry.source)
        setAnimeDefaultEpisodeFlags.await(entry)
        addTracks.bindEnhancedTrackers(entry, source)
        updateAnime.awaitUpdateFavorite(entry.id, true)
    }
}
// FOX <--
