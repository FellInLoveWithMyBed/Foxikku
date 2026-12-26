// FOX -->
// Details and chapters of one manga, fetched in one call.
//
// Ported from Mihon, extensions-lib 1.6. A source built for 1.6 returns this from
// MangaSource.getMangaUpdate instead of the two separate calls.
package eu.kanade.tachiyomi.source.model

@Suppress("UNUSED")
class SMangaUpdate(
    val manga: SManga,
    val chapters: List<SChapter>,
)
// FOX <--
