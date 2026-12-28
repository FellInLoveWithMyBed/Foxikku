package eu.kanade.domain.source.interactor

// FOX --> source categories, ported from Anikku RenameSourceCategory
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet
// FOX <--

class RenameSourceCategory(
    private val preferences: SourcePreferences,
    private val createSourceCategory: CreateSourceCategory,
) {

    // FOX -->
    fun await(categoryOld: String, categoryNew: String, isAnime: Boolean = false): CreateSourceCategory.Result {
        when (val result = createSourceCategory.await(categoryNew, isAnime)) {
            CreateSourceCategory.Result.InvalidName -> return result
            CreateSourceCategory.Result.Success -> {}
        }

        val sourcesInCategories = if (isAnime) {
            preferences.sourcesTabAnimeSourcesInCategories()
        } else {
            preferences.sourcesTabSourcesInCategories()
        }
        sourcesInCategories.getAndSet { sources ->
            sources.map {
                val index = it.indexOf('|')
                if (index != -1 && it.substring(index + 1) == categoryOld) {
                    it.substring(0, index + 1) + categoryNew
                } else {
                    it
                }
            }.toSet()
        }

        val categories = if (isAnime) {
            preferences.sourcesTabAnimeCategories()
        } else {
            preferences.sourcesTabCategories()
        }
        categories.getAndSet { it.minus(categoryOld).plus(categoryNew) }

        return CreateSourceCategory.Result.Success
    }
    // FOX <--
}
