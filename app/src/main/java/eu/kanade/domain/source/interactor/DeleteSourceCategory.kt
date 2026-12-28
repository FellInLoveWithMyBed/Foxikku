package eu.kanade.domain.source.interactor

// FOX --> source categories, ported from Anikku DeleteSourceCategory
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.preference.minusAssign
// FOX <--

class DeleteSourceCategory(private val preferences: SourcePreferences) {

    // FOX -->
    fun await(category: String, isAnime: Boolean = false) {
        val sourcesInCategories = if (isAnime) {
            preferences.sourcesTabAnimeSourcesInCategories()
        } else {
            preferences.sourcesTabSourcesInCategories()
        }
        sourcesInCategories.getAndSet { sources ->
            sources.filterNot { it.substringAfter('|', "") == category }.toSet()
        }

        val categories = if (isAnime) {
            preferences.sourcesTabAnimeCategories()
        } else {
            preferences.sourcesTabCategories()
        }
        categories -= category
    }
    // FOX <--
}
