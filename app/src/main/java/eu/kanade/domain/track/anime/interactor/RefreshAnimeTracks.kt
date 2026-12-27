package eu.kanade.domain.track.anime.interactor

import android.app.Application
import eu.kanade.domain.track.anime.model.toDbTrack
import eu.kanade.domain.track.anime.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.sync_progress_from_trackers_up_to_episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class RefreshAnimeTracks(
    private val getTracks: GetAnimeTracks,
    private val trackerManager: TrackerManager,
    private val insertTrack: InsertAnimeTrack,
    private val syncEpisodeProgressWithTrack: SyncEpisodeProgressWithTrack,
) {

    /**
     * Fetches updated tracking data from all logged in trackers.
     *
     * @return Failed updates.
     */
    suspend fun await(
        animeId: Long,
        // FOX --> two-way tracker sync, ported from Komikku
        enhancedTrackersOnly: Boolean = true,
        // FOX <--
    ): List<Pair<Tracker?, Throwable>> {
        return supervisorScope {
            return@supervisorScope getTracks.await(animeId)
                .map { it to trackerManager.get(it.trackerId) }
                .filter { (_, service) -> service?.isLoggedIn == true }
                .map { (track, service) ->
                    async {
                        return@async try {
                            val updatedTrack = service!!.animeService.refresh(track.toDbTrack()).toDomainTrack()!!
                            insertTrack.await(updatedTrack)
                            // FOX --> two-way tracker sync, ported from Komikku
                            syncEpisodeProgressWithTrack.await(
                                animeId,
                                updatedTrack,
                                service.animeService,
                                enhancedTrackersOnly,
                            )?.let {
                                val context = Injekt.get<Application>()
                                withUIContext {
                                    context.toast(
                                        context.stringResource(
                                            FXMR.strings.sync_progress_from_trackers_up_to_episode,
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
