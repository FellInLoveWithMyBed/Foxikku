package eu.kanade.domain.track

import android.content.Context
import eu.kanade.domain.track.anime.interactor.TrackEpisode
import eu.kanade.domain.track.anime.store.DelayedAnimeTrackingStore
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.isOnline
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.domain.track.anime.model.AnimeTrack

class TrackEpisodeTest {
    @Test
    fun `online tracker failure queues episode progress`() = runBlocking {
        mockkStatic("eu.kanade.tachiyomi.util.system.NetworkExtensionsKt")
        try {
            val context = mockk<Context>()
            val getTracks = mockk<GetAnimeTracks>()
            val trackerManager = mockk<TrackerManager>()
            val tracker = mockk<BaseTracker>()
            val animeService = mockk<AnimeTracker>()
            val insertTrack = mockk<InsertAnimeTrack>()
            val store = mockk<DelayedAnimeTrackingStore>(relaxed = true)
            val track = AnimeTrack(1, 2, 3, 4, null, "Anime", 1.0, 12, 1, 0.0, "", 0, 0, false)
            coEvery { getTracks.await(2) } returns listOf(track)
            every { trackerManager.get(3) } returns tracker
            every { tracker.isLoggedIn } returns true
            every { tracker.animeService } returns animeService
            every { context.isOnline() } returns true
            coEvery { animeService.refresh(any()) } throws IllegalStateException("tracker failed")

            TrackEpisode(getTracks, trackerManager, insertTrack, store).await(context, 2, 5.0, false)

            io.mockk.verify(exactly = 1) { store.addAnime(1, 5.0) }
            coVerify(exactly = 0) { insertTrack.await(any()) }
        } finally {
            unmockkStatic("eu.kanade.tachiyomi.util.system.NetworkExtensionsKt")
        }
    }
}
