// FOX --> Custom manga info, ported from Komikku (tachiyomi.domain.manga.model.CustomMangaInfo).
package tachiyomi.domain.entries.manga.model

/**
 * Values the user typed over the values of the source. A null field means that
 * the value of the source is used. [id] is the id of the manga.
 */
data class CustomMangaInfo(
    val id: Long,
    val title: String? = null,
    val author: String? = null,
    val artist: String? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
    val genre: List<String>? = null,
    val status: Long? = null,
) {
    val isEmpty: Boolean
        get() = title == null &&
            author == null &&
            artist == null &&
            thumbnailUrl == null &&
            description == null &&
            genre == null &&
            status == null
}
// FOX <--
