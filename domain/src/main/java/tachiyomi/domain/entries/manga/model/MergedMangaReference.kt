package tachiyomi.domain.entries.manga.model

// FOX --> merged entries, ported from Komikku
data class MergedMangaReference(
    // Tag identifier, unique
    val id: Long,

    // The manga where it grabs the updated manga info
    val isInfoManga: Boolean,

    // If false the manga will not grab chapter updates
    val getChapterUpdates: Boolean,

    // The mode in which the chapters are handled, only set in the main merge reference
    val chapterSortMode: Int,

    // Chapter priority the deduplication uses
    val chapterPriority: Int,

    // Set if you want it to download new chapters
    val downloadChapters: Boolean,

    // Merged manga this reference is attached to
    val mergeId: Long?,

    // Merged manga url this reference is attached to
    val mergeUrl: String,

    // Manga id included in the merge this reference is attached to
    val mangaId: Long?,

    // Manga url included in the merge this reference is attached to
    val mangaUrl: String,

    // Source of the manga that is merged into this merge
    val mangaSourceId: Long,
) {
    companion object {
        const val CHAPTER_SORT_NONE = 0
        const val CHAPTER_SORT_PRIORITY = 1
        const val CHAPTER_SORT_MOST_CHAPTERS = 2
        const val CHAPTER_SORT_HIGHEST_CHAPTER_NUMBER = 3
    }
}
// FOX <--
