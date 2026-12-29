package eu.kanade.tachiyomi.ui.player.utils

import androidx.core.os.LocaleListCompat
import eu.kanade.tachiyomi.ui.player.PlayerViewModel.VideoTrack
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale

class TrackSelect(
    private val subtitlePreferences: SubtitlePreferences = Injekt.get(),
    private val audioPreferences: AudioPreferences = Injekt.get(),
) {

    fun getPreferredTrackIndex(tracks: List<VideoTrack>, subtitle: Boolean = true): VideoTrack? {
        val prefLangs = if (subtitle) {
            subtitlePreferences.preferredSubLanguages().get()
        } else {
            audioPreferences.preferredAudioLanguages().get()
        }.split(",").filter(String::isNotEmpty).map(String::trim)

        val whitelist = if (subtitle) {
            subtitlePreferences.subtitleWhitelist().get()
        } else {
            ""
        }.split(",").filter(String::isNotEmpty).map(String::trim)

        val blacklist = if (subtitle) {
            subtitlePreferences.subtitleBlacklist().get()
        } else {
            ""
        }.split(",").filter(String::isNotEmpty).map(String::trim)

        // FOX --> compare normalized language keys so 2-letter codes, 3-letter codes (also the
        // bibliographic ones such as "fre", "ger", "chi") and full names in the title all match
        val preferredKeys = prefLangs.map(::languageKeys).filter { it.isNotEmpty() }.ifEmpty {
            listOf(deviceLocaleKeys())
        }

        val chosenKeys = preferredKeys.firstOrNull { keys ->
            tracks.any { track -> matchesLanguage(track, keys) }
        } ?: return null

        val filtered = tracks.withIndex()
            .filterNot { (_, track) ->
                blacklist.any { track.name.contains(it, true) }
            }
            .filter { (_, track) ->
                matchesLanguage(track, chosenKeys)
            }
        // FOX <--

        return filtered.firstOrNull { (_, track) ->
            whitelist.any { track.name.contains(it, true) }
        }?.value ?: filtered.getOrNull(0)?.value
    }

    // FOX --> track to use when no preferred language matches: skip blacklisted tracks and
    // extra tracks such as forced-only or signs/songs tracks
    fun getFallbackTrackIndex(tracks: List<VideoTrack>): VideoTrack? {
        if (tracks.isEmpty()) return null
        val blacklist = subtitlePreferences.subtitleBlacklist().get()
            .split(",").filter(String::isNotEmpty).map(String::trim)
        val usable = tracks.filterNot { track ->
            blacklist.any { track.name.contains(it, true) }
        }
        val normal = usable.firstOrNull { track ->
            val name = track.name.lowercase()
            UNWANTED_SUBTITLE_WORDS.none { name.contains(it) }
        }
        return normal ?: usable.firstOrNull()
    }

    private fun matchesLanguage(track: VideoTrack, keys: Set<String>): Boolean {
        val language = track.language?.trim().orEmpty()
        if (language.isNotEmpty() && languageKeys(language).any { it in keys }) return true
        val name = track.name.trim()
        if (name.isEmpty()) return false
        if (name.lowercase() in keys) return true
        val words = name.lowercase().split(NON_WORD).filter { it.isNotEmpty() }
        return words.any { it in keys }
    }

    private fun languageKeys(raw: String): Set<String> {
        val value = raw.trim().lowercase()
        if (value.isEmpty()) return emptySet()
        val keys = mutableSetOf(value)
        runCatching { Locale(value) }.getOrNull()?.let { keys += localeKeys(it) }
        val base = value.substringBefore('-').substringBefore('_')
        if (base != value) {
            keys += base
            runCatching { Locale(base) }.getOrNull()?.let { keys += localeKeys(it) }
        }
        return keys
    }

    private fun localeKeys(locale: Locale): Set<String> {
        val keys = mutableSetOf<String>()
        val language = locale.language.lowercase()
        if (language.isNotEmpty() && language != "und") keys += language
        runCatching { locale.isO3Language.lowercase() }.getOrNull()
            ?.takeIf { it.isNotEmpty() && it != "und" }?.let { keys += it }
        listOf(Locale.ENGLISH, locale).forEach { displayLocale ->
            locale.getDisplayName(displayLocale)
                .substringBefore(" (")
                .lowercase()
                .takeIf { text -> text != "unknown language" && text.any { c -> c.isLetter() } }
                ?.let { keys += it }
        }
        return keys
    }

    private fun deviceLocaleKeys(): Set<String> {
        val locale = LocaleListCompat.getDefault()[0] ?: Locale.getDefault()
        return localeKeys(locale).ifEmpty { languageKeys(locale.language) }
    }
    // FOX <--

    companion object {
        private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
        private val UNWANTED_SUBTITLE_WORDS = listOf("forced", "signs", "songs", "commentary", "sdh")
    }
}
