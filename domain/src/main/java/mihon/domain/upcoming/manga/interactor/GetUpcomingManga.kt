package mihon.domain.upcoming.manga.interactor

import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_VIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_OUTSIDE_RELEASE_PERIOD
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZonedDateTime

// FOX --> to-be-updated list, ported from Komikku GetUpcomingManga
class GetUpcomingManga(
    private val mangaRepository: MangaRepository,
    // FOX -->
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val mangaFetchInterval: MangaFetchInterval = Injekt.get(),
    // FOX <--
) {

    private val includedStatuses = setOf(
        SManga.ONGOING.toLong(),
        SManga.PUBLISHING_FINISHED.toLong(),
    )

    suspend fun subscribe(): Flow<List<Manga>> {
        return mangaRepository.getUpcomingManga(includedStatuses)
    }

    // FOX --> the entries the next library update will check, same rules as MangaLibraryUpdateJob
    suspend fun updatingMangas(): List<Manga> {
        val libraryManga = getLibraryManga.await()

        val categoriesToUpdate = libraryPreferences.mangaUpdateCategories().get().map { it.toLong() }
        val includedManga = if (categoriesToUpdate.isNotEmpty()) {
            libraryManga.filter { it.category in categoriesToUpdate }
        } else {
            libraryManga
        }

        val categoriesToExclude = libraryPreferences.mangaUpdateCategoriesExclude().get().map { it.toLong() }
        val excludedMangaIds = if (categoriesToExclude.isNotEmpty()) {
            libraryManga.filter { it.category in categoriesToExclude }.map { it.manga.id }
        } else {
            emptyList()
        }

        val restrictions = libraryPreferences.autoUpdateItemRestrictions().get()
        val (_, fetchWindowUpperBound) = mangaFetchInterval.getWindow(ZonedDateTime.now())

        return includedManga
            .filterNot { it.manga.id in excludedMangaIds }
            .distinctBy { it.manga.id }
            .filter {
                when {
                    it.manga.updateStrategy != UpdateStrategy.ALWAYS_UPDATE -> false
                    ENTRY_NON_COMPLETED in restrictions && it.manga.status.toInt() == SManga.COMPLETED -> false
                    ENTRY_HAS_UNVIEWED in restrictions && it.unreadCount != 0L -> false
                    ENTRY_NON_VIEWED in restrictions && it.totalChapters > 0L && !it.hasStarted -> false
                    ENTRY_OUTSIDE_RELEASE_PERIOD in restrictions && it.manga.nextUpdate > fetchWindowUpperBound -> false
                    else -> true
                }
            }
            .map { it.manga }
            .sortedWith(compareBy({ it.nextUpdate }, { it.title }))
    }
    // FOX <--
}
