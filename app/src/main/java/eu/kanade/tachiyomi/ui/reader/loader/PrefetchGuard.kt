package eu.kanade.tachiyomi.ui.reader.loader

/**
 * Separates page prefetch work of two chapters. [cancel] makes every prefetch that started
 * before the chapter switch stale, so it is skipped and cannot touch the new chapter's cache.
 */
internal class PrefetchGuard {

    @Volatile
    private var generation = 0

    fun current(): Int = generation

    fun cancel() {
        generation++
    }

    fun isCurrent(startedAt: Int): Boolean = startedAt == generation
}
