package eu.kanade.tachiyomi.ui.deeplink.manga

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.ResolvableSource
import eu.kanade.tachiyomi.source.online.UriType
import eu.kanade.tachiyomi.util.MangaUpdateMutex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChapterByUrlAndMangaId
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class DeepLinkMangaScreenModel(
    query: String = "",
    private val sourceManager: MangaSourceManager = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val getChapterByUrlAndMangaId: GetChapterByUrlAndMangaId = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId = Injekt.get(),
    private val syncChaptersWithSource: SyncChaptersWithSource = Injekt.get(),
) : StateScreenModel<DeepLinkMangaScreenModel.State>(State.Loading) {

    init {
        screenModelScope.launchIO {
            // FOX --> catch database and network errors, log the cause and show an error state
            try {
                val source = sourceManager.getCatalogueSources()
                    .filterIsInstance<ResolvableSource>()
                    .firstOrNull { it.getUriType(query) != UriType.Unknown }

                val manga = source?.getManga(query)?.let {
                    getMangaFromSManga(it, source.id)
                }

                val chapter = if (source?.getUriType(query) == UriType.Chapter && manga != null) {
                    source.getChapter(query)?.let { getChapterFromSChapter(it, manga, source) }
                } else {
                    null
                }

                mutableState.update {
                    if (manga == null) {
                        State.NoResults
                    } else {
                        if (chapter == null) {
                            State.Result(manga)
                        } else {
                            State.Result(manga, chapter.id)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)

                mutableState.update { State.Error(e) }
            }
            // FOX <--
        }
    }

    private suspend fun getChapterFromSChapter(sChapter: SChapter, manga: Manga, source: MangaSource): Chapter? {
        val localChapter = getChapterByUrlAndMangaId.await(sChapter.url, manga.id)

        return if (localChapter == null) {
            // FOX --> one combined call, so extensions built for extensions-lib 1.6 work
            val knownChapters = getChaptersByMangaId.await(manga.id).map { it.toSChapter() }
            val sourceChapters = MangaUpdateMutex.withLock(manga.id) {
                source.getMangaUpdate(
                    manga = manga.toSManga(),
                    chapters = knownChapters,
                    fetchDetails = false,
                    fetchChapters = true,
                )
            }.chapters
            // FOX <--
            val newChapters = syncChaptersWithSource.await(sourceChapters, manga, source, false)
            newChapters.find { it.url == sChapter.url }
        } else {
            localChapter
        }
    }

    private suspend fun getMangaFromSManga(sManga: SManga, sourceId: Long): Manga {
        return getMangaByUrlAndSourceId.await(sManga.url, sourceId)
            ?: networkToLocalManga.await(sManga.toDomainManga(sourceId))
    }

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data object NoResults : State

        @Immutable
        data class Result(val manga: Manga, val chapterId: Long? = null) : State

        @Immutable
        data class Error(val throwable: Throwable) : State
    }
}
