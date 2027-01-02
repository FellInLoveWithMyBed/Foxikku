package tachiyomi.domain.items.chapter.interactor

import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.entries.manga.model.MergedMangaReference
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.repository.ChapterRepository

// FOX --> merged entries, ported from Komikku
class GetMergedChaptersByMangaId(
    private val chapterRepository: ChapterRepository,
    private val getMergedReferencesById: GetMergedReferencesById,
) {

    suspend fun await(
        mangaId: Long,
        dedupe: Boolean = true,
        applyFilter: Boolean = false,
    ): List<Chapter> {
        return transformMergedChapters(
            getMergedReferencesById.await(mangaId),
            getFromDatabase(mangaId, applyFilter),
            dedupe,
        )
    }

    suspend fun subscribe(
        mangaId: Long,
        dedupe: Boolean = true,
        applyFilter: Boolean = false,
    ): Flow<List<Chapter>> {
        return try {
            chapterRepository.getMergedChapterByMangaIdAsFlow(mangaId, applyFilter)
                .combine(getMergedReferencesById.subscribe(mangaId)) { chapters, references ->
                    transformMergedChapters(references, chapters, dedupe)
                }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            flowOf(emptyList())
        }
    }

    private suspend fun getFromDatabase(
        mangaId: Long,
        applyFilter: Boolean = false,
    ): List<Chapter> {
        return try {
            chapterRepository.getMergedChapterByMangaId(mangaId, applyFilter)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            emptyList()
        }
    }

    private fun transformMergedChapters(
        mangaReferences: List<MergedMangaReference>,
        chapterList: List<Chapter>,
        dedupe: Boolean,
    ): List<Chapter> {
        return if (dedupe) dedupeChapterList(mangaReferences, chapterList) else chapterList
    }

    private fun dedupeChapterList(
        mangaReferences: List<MergedMangaReference>,
        chapterList: List<Chapter>,
    ): List<Chapter> {
        val sortMode = mangaReferences
            .firstOrNull { it.mangaSourceId == MERGED_SOURCE_ID }
            ?.chapterSortMode
            ?: MergedMangaReference.CHAPTER_SORT_NONE
        return dedupeChapters(sortMode, mangaReferences, chapterList)
    }
}
// FOX <--

// FOX --> pure dedupe helpers, ported from Komikku
internal fun findSourceWithMostChapters(chapterList: List<Chapter>): Long? {
    return chapterList.groupBy { it.mangaId }.maxByOrNull { it.value.size }?.key
}

internal fun findSourceWithHighestChapterNumber(chapterList: List<Chapter>): Long? {
    return chapterList.maxByOrNull { it.chapterNumber }?.mangaId
}

internal fun dedupeChaptersByPriority(
    mangaReferences: List<MergedMangaReference>,
    chapterList: List<Chapter>,
): List<Chapter> {
    val sortedChapterList = mutableListOf<Chapter>()

    var existingChapterIndex: Int
    chapterList.groupBy { it.mangaId }
        .entries
        .sortedBy { (mangaId) ->
            mangaReferences.find { it.mangaId == mangaId }?.chapterPriority ?: Int.MAX_VALUE
        }
        .forEach { (_, chapters) ->
            existingChapterIndex = -1
            chapters.forEach { chapter ->
                val oldChapterIndex = existingChapterIndex
                if (chapter.isRecognizedNumber) {
                    existingChapterIndex = sortedChapterList.indexOfFirst {
                        it.isRecognizedNumber &&
                            it.chapterNumber == chapter.chapterNumber &&
                            it.mangaId != chapter.mangaId
                    }
                    if (existingChapterIndex == -1) {
                        sortedChapterList.add(oldChapterIndex + 1, chapter)
                        existingChapterIndex = oldChapterIndex + 1
                    }
                } else {
                    sortedChapterList.add(oldChapterIndex + 1, chapter)
                    existingChapterIndex = oldChapterIndex + 1
                }
            }
        }

    return sortedChapterList.mapIndexed { index, chapter ->
        chapter.copy(sourceOrder = index.toLong())
    }
}

/**
 * Applies [mode] (a *SORT_MODE constant of [MergedMangaReference]) to [chapterList].
 */
internal fun dedupeChapters(
    mode: Int,
    mangaReferences: List<MergedMangaReference>,
    chapterList: List<Chapter>,
): List<Chapter> {
    return when (mode) {
        MergedMangaReference.CHAPTER_SORT_PRIORITY -> dedupeChaptersByPriority(mangaReferences, chapterList)

        MergedMangaReference.CHAPTER_SORT_MOST_CHAPTERS -> {
            findSourceWithMostChapters(chapterList)?.let { mangaId ->
                chapterList.filter { it.mangaId == mangaId }
            } ?: chapterList
        }

        MergedMangaReference.CHAPTER_SORT_HIGHEST_CHAPTER_NUMBER -> {
            findSourceWithHighestChapterNumber(chapterList)?.let { mangaId ->
                chapterList.filter { it.mangaId == mangaId }
            } ?: chapterList
        }

        else -> chapterList
    }
}
// FOX <--
