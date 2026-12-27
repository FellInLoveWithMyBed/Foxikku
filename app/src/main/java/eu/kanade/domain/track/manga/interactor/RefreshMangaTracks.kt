package eu.kanade.domain.track.manga.interactor

import android.app.Application
import eu.kanade.domain.track.manga.model.toDbTrack
import eu.kanade.domain.track.manga.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.sync_progress_from_trackers_up_to_chapter
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class RefreshMangaTracks(
    private val getTracks: GetMangaTracks,
    private val trackerManager: TrackerManager,
    private val insertTrack: InsertMangaTrack,
    private val syncChapterProgressWithTrack: SyncChapterProgressWithTrack,
) {

    /**
     * Fetches updated tracking data from all logged in trackers.
     *
     * @return Failed updates.
     */
    suspend fun await(
        mangaId: Long,
        // FOX --> two-way tracker sync, ported from Komikku
        enhancedTrackersOnly: Boolean = true,
        // FOX <--
    ): List<Pair<Tracker?, Throwable>> {
        return supervisorScope {
            return@supervisorScope getTracks.await(mangaId)
                .map { it to trackerManager.get(it.trackerId) }
                .filter { (_, service) -> service?.isLoggedIn == true }
                .map { (track, service) ->
                    async {
                        return@async try {
                            val updatedTrack = service!!.mangaService.refresh(track.toDbTrack()).toDomainTrack()!!
                            insertTrack.await(updatedTrack)
                            // FOX --> two-way tracker sync, ported from Komikku
                            syncChapterProgressWithTrack.await(
                                mangaId,
                                updatedTrack,
                                service.mangaService,
                                enhancedTrackersOnly,
                            )?.let {
                                val context = Injekt.get<Application>()
                                withUIContext {
                                    context.toast(
                                        context.stringResource(
                                            FXMR.strings.sync_progress_from_trackers_up_to_chapter,
                                            it,
                                        ),
                                    )
                                }
                            }
                            // FOX <--
                            null
                        } catch (e: Throwable) {
                            service to e
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }
}
