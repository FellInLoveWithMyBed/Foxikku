package eu.kanade.domain.source.anime.interactor

import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.anime.model.Pin
import tachiyomi.domain.source.anime.model.Pins
import tachiyomi.domain.source.anime.repository.AnimeSourceRepository
import tachiyomi.source.local.entries.anime.LocalAnimeSource

class GetEnabledAnimeSources(
    private val repository: AnimeSourceRepository,
    private val preferences: SourcePreferences,
) {

    fun subscribe(): Flow<List<AnimeSource>> {
        return combine(
            preferences.pinnedAnimeSources().changes(),
            preferences.enabledLanguages().changes(),
            combine(
                preferences.disabledAnimeSources().changes(),
                preferences.lastUsedAnimeSource().changes(),
            ) { a, b -> Pair(a, b) },
            // FOX -->
            preferences.sourcesTabAnimeSourcesInCategories().changes(),
            // FOX <--
            repository.getAnimeSources(),
        ) {
                pinnedSourceIds,
                enabledLanguages,
                (disabledSources, lastUsedSource),
                sourcesInCategories,
                sources,
            ->
            sources
                .filter { it.lang in enabledLanguages || it.id == LocalAnimeSource.ID }
                .filterNot { it.id.toString() in disabledSources }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .flatMap {
                    val flag = if ("${it.id}" in pinnedSourceIds) Pins.pinned else Pins.unpinned
                    // FOX -->
                    val source = it.copy(
                        pin = flag,
                        category = sourcesInCategories.categoryOf(it.id),
                    )
                    // FOX <--
                    val toFlatten = mutableListOf(source)
                    if (source.id == lastUsedSource) {
                        toFlatten.add(source.copy(isUsedLast = true, pin = source.pin - Pin.Actual))
                    }
                    toFlatten
                }
        }
            .distinctUntilChanged()
    }
}

// FOX --> "sourceId|category" entries, ported from Anikku
private fun Set<String>.categoryOf(sourceId: Long): String? {
    return firstOrNull { it.substringBefore('|') == sourceId.toString() }?.substringAfter('|')
}
// FOX <--
