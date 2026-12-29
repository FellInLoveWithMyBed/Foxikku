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

    @Test
    fun `title with a language code matches when the language tag is empty`() {
        val tracks = listOf(
            VideoTrack(id = 0, name = "en", language = null),
            VideoTrack(id = 1, name = "it", language = null),
        )
        subtitlePreferences.preferredSubLanguages().set("it")

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true)?.id shouldBe 1
    }

    @Test
    fun `bibliographic three letter language tag matches the two letter preference`() {
        val tracks = listOf(
            VideoTrack(id = 0, name = "Track 1", language = "eng"),
            VideoTrack(id = 1, name = "Track 2", language = "ger"),
        )
        subtitlePreferences.preferredSubLanguages().set("de")

        trackSelect.getPreferredTrackIndex(tracks, subtitle = true)?.id shouldBe 1
    }

    @Test
    fun `fallback skips forced and blacklisted tracks`() {
        subtitlePreferences.subtitleBlacklist().set("Signs")
        val tracks = listOf(
            VideoTrack(id = 0, name = "English Signs", language = "eng"),
            VideoTrack(id = 1, name = "French Forced", language = "fre"),
            VideoTrack(id = 2, name = "Spanish", language = "spa"),
        )

        trackSelect.getFallbackTrackIndex(tracks)?.id shouldBe 2
    }
}
