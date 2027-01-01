package eu.kanade.domain.track

import android.content.Context
import android.content.SharedPreferences
import eu.kanade.domain.track.anime.store.DelayedAnimeTrackingStore
import eu.kanade.domain.track.manga.store.DelayedMangaTrackingStore
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class DelayedTrackingStoreTest {
    @Test
    fun `manga and anime read only their own queue when ids overlap`() {
        val context = mockk<Context>()
        val mangaPreferences = mockk<SharedPreferences>()
        val animePreferences = mockk<SharedPreferences>()
        every { context.getSharedPreferences("tracking_queue_manga", Context.MODE_PRIVATE) } returns mangaPreferences
        every { context.getSharedPreferences("tracking_queue_anime", Context.MODE_PRIVATE) } returns animePreferences
        every { mangaPreferences.all } returns mapOf("1" to 12f)
        every { animePreferences.all } returns mapOf("1" to 3f)

        val manga = DelayedMangaTrackingStore(context).getMangaItems().single()
        val anime = DelayedAnimeTrackingStore(context).getAnimeItems().single()

        manga.trackId shouldBe 1L
        manga.lastChapterRead shouldBe 12f
        anime.trackId shouldBe 1L
        anime.lastEpisodeSeen shouldBe 3f
        verify(exactly = 0) { context.getSharedPreferences("tracking_queue", any()) }
    }
}
