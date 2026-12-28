package tachiyomi.domain.source.anime.model

data class AnimeSource(
    val id: Long,
    val lang: String,
    val name: String,
    val supportsLatest: Boolean,
    val isStub: Boolean,
    val pin: Pins = Pins.unpinned,
    val isUsedLast: Boolean = false,
    // FOX --> source categories, ported from Anikku. null is the default group.
    val category: String? = null,
    // FOX <--
) {

    val visualName: String
        get() = when {
            lang.isEmpty() -> name
            else -> "$name (${lang.uppercase()})"
        }

    val key: () -> String = {
        when {
            // FOX -->
            isUsedLast -> "$id-lastused-${category.orEmpty()}"

            category != null -> "$id-$category"

            // FOX <--
            else -> "$id"
        }
    }
}
