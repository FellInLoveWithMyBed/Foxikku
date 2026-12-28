package eu.kanade.tachiyomi.network

// FOX --> installed WebView Chrome version in the default user agent (Anikku, 26 Dec 2026)
import eu.kanade.tachiyomi.util.system.WebViewUtil
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
// FOX <--

class NetworkPreferences(
    private val preferenceStore: PreferenceStore,
    private val verboseLogging: Boolean = false,
) {

    fun verboseLogging(): Preference<Boolean> {
        return preferenceStore.getBoolean("verbose_logging", verboseLogging)
    }

    fun dohProvider(): Preference<Int> {
        return preferenceStore.getInt("doh_provider", -1)
    }

    // FOX --> read it once: the function runs for every request, and asking Android for the WebView version can be
    // a call to another process (Anikku, 26 Dec 2026)
    private val defaultUserAgentValue by lazy { WebViewUtil.getDefaultUserAgent() }
    // FOX <--

    fun defaultUserAgent(): Preference<String> {
        return preferenceStore.getString(
            "default_user_agent",
            // FOX --> installed WebView Chrome version in the default user agent (Anikku, 26 Dec 2026)
            defaultUserAgentValue,
            // FOX <--
        )
    }
}
