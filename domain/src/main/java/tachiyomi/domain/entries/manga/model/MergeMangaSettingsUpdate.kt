package tachiyomi.domain.entries.manga.model

// FOX --> merged entries, ported from Komikku
data class MergeMangaSettingsUpdate(
    val id: Long,
    val isInfoManga: Boolean?,
    val getChapterUpdates: Boolean?,
    val chapterPriority: Int?,
    val downloadChapters: Boolean?,
    val chapterSortMode: Int?,
)
// FOX <--
