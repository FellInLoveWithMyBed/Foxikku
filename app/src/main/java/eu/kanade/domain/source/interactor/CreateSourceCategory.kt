package eu.kanade.domain.source.interactor

// FOX --> source categories, ported from Anikku CreateSourceCategory
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.plusAssign
// FOX <--

class CreateSourceCategory(private val preferences: SourcePreferences) {

    // FOX -->
    fun await(category: String, isAnime: Boolean = false): Result {
        if (category.isBlank() || category.contains("|")) {
            return Result.InvalidName
        }

        val preference = if (isAnime) {
            preferences.sourcesTabAnimeCategories()
        } else {
            preferences.sourcesTabCategories()
        }
        preference += category

        return Result.Success
    }
    // FOX <--

    sealed class Result {
        data object InvalidName : Result()
        data object Success : Result()
    }
}
