package eu.kanade.domain.source.interactor

// FOX --> source categories, ported from Anikku GetSourceCategories
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
// FOX <--

class GetSourceCategories(
    private val preferences: SourcePreferences,
) {

    // FOX -->
    fun subscribe(isAnime: Boolean = false): Flow<List<String>> {
        val preference = if (isAnime) {
            preferences.sourcesTabAnimeCategories()
        } else {
            preferences.sourcesTabCategories()
        }
        return preference.changes().map { it.sortedWith(String.CASE_INSENSITIVE_ORDER) }
    }
    // FOX <--
}
