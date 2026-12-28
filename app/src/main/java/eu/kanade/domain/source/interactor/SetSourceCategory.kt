package eu.kanade.domain.source.interactor

// FOX --> source categories, adapted from Anikku SetSourceCategories
// Anikku lets one source sit in many categories. Foxikku keeps one category per source,
// so this replaces the membership of one source.
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet
// FOX <--

class SetSourceCategory(
    private val preferences: SourcePreferences,
) {

    // FOX -->
    fun await(sourceId: Long, category: String?, isAnime: Boolean = false) {
        val sourceIdString = sourceId.toString()
        val sourcesInCategories = if (isAnime) {
            preferences.sourcesTabAnimeSourcesInCategories()
        } else {
            preferences.sourcesTabSourcesInCategories()
        }
        sourcesInCategories.getAndSet { sources ->
            val withoutThisSource = sources.filterNot { it.substringBefore('|') == sourceIdString }
            if (category.isNullOrBlank()) {
                withoutThisSource.toSet()
            } else {
                (withoutThisSource + "$sourceIdString|$category").toSet()
            }
        }
    }
    // FOX <--
}
