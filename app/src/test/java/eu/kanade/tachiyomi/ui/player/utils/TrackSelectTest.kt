package eu.kanade.tachiyomi.ui.player.utils

import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.ui.player.PlayerViewModel.VideoTrack
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TrackSelectTest {

    private val subtitlePreferences = SubtitlePreferences(FakePreferenceStore()).apply {
        preferredSubLanguages().set("en,ja")
    }
    private val audioPreferences = AudioPreferences(FakePreferenceStore()).apply {
        preferredAudioLanguages().set("jpn")
    }
    private val trackSelect = TrackSelect(subtitlePreferences, audioPreferences)

    @Test
    fun `audio track choice is kept for the next episode`() {
        val episodeOne = listOf(
            VideoTrack(id = 0, name = "English", language = "eng"),
            VideoTrack(id = 1, name = "Japanese", language = "jpn"),
        )
        val episodeTwo = listOf(
            VideoTrack(id = 0, name = "English Stereo", language = "eng"),
            VideoTrack(id = 1, name = "Japanese Stereo", language = "jpn"),
        )

        trackSelect.getPreferredTrackIndex(episodeOne, subtitle = false)?.id shouldBe 1
        trackSelect.getPreferredTrackIndex(episodeTwo, subtitle = false)?.id shouldBe 1
    }

    @Test
    fun `subtitle language falls back to the next preferred one when the first is missing`() {
        val tracks = listOf(
            VideoTrack(id = 0, name = "English", language = "eng"),
            VideoTrack(id = 1, name = "French", language = "fra"),
        )

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true)?.id shouldBe 0
    }

    @Test
    fun `blacklisted subtitle track is never chosen`() {
        subtitlePreferences.subtitleBlacklist().set("Signs")
        val tracks = listOf(
            VideoTrack(id = 0, name = "English Signs & Songs", language = "eng"),
            VideoTrack(id = 1, name = "English Full", language = "eng"),
            VideoTrack(id = 2, name = "Japanese", language = "jpn"),
        )

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true)?.id shouldBe 1
    }

    @Test
    fun `whitelisted subtitle track is preferred inside the chosen language`() {
        subtitlePreferences.subtitleWhitelist().set("Full")
        val tracks = listOf(
            VideoTrack(id = 0, name = "English Signs", language = "eng"),
            VideoTrack(id = 1, name = "English Full", language = "eng"),
        )

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true)?.id shouldBe 1
    }

    @Test
    fun `no match returns null so the caller can pick a default`() {
        val tracks = listOf(
            VideoTrack(id = 0, name = "French", language = "fra"),
        )

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true) shouldBe null
    }
}
