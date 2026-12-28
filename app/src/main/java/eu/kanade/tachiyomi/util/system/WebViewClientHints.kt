// FOX --> WebView client hints, ported from Anikku (26 Dec 2026).
// The helper lives in the app module because androidx.webkit is an app dependency. App.onCreate
// installs setUserAgent in WebViewUtil.userAgentSetter, so the Cloudflare WebView in core/common
// WebViewInterceptor gets the hints too. Move it to core/common WebViewUtil when core/common has
// androidx.webkit.
package eu.kanade.tachiyomi.util.system

import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Sets the user agent along with the matching user agent metadata, which Chromium uses to populate
 * the `Sec-CH-UA` client hints. Without this the hints keep advertising the real WebView brand and
 * version, contradicting the spoofed user agent.
 */
fun WebView.setUserAgent(userAgent: String) {
    settings.userAgentString = userAgent

    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return

    val versionMatch = CHROME_VERSION_REGEX.find(userAgent)
        ?: return setNonChromeClientHints(userAgent)
    val majorVersion = versionMatch.groupValues[1]
    val fullVersion = majorVersion + versionMatch.groupValues[2].ifEmpty { ".0.0.0" }

    try {
        val metadata = WebSettingsCompat.getUserAgentMetadata(settings)
        // Chrome reduces the user agent to "<major>.0.0.0", but its client hints keep the exact version
        val hintFullVersion = metadata.fullVersion?.takeIf { it.substringBefore('.') == majorVersion }
            ?: fullVersion
        val brandVersionList = chromeBrandVersions(majorVersion.toInt(), hintFullVersion).map { (brand, major, full) ->
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand(brand)
                .setMajorVersion(major)
                .setFullVersion(full)
                .build()
        }

        WebSettingsCompat.setUserAgentMetadata(
            settings,
            UserAgentMetadata.Builder(metadata)
                .setBrandVersionList(brandVersionList)
                .setFullVersion(hintFullVersion)
                .setDevice(userAgent)
                .build(),
        )
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to set user agent metadata" }
    }
}

/**
 * Firefox and Safari send no client hints, but a WebView can't be told to send none: an empty brand list brings its own
 * brands back. Keep only the meaningless GREASE brand it adds to them, so that the hints don't name Chromium.
 */
private fun WebView.setNonChromeClientHints(userAgent: String) {
    try {
        val metadata = WebSettingsCompat.getUserAgentMetadata(settings)
        val greaseBrands = metadata.brandVersionList.filter {
            it.brand != WEBVIEW_BRAND && it.brand != CHROMIUM_BRAND
        }
        val builder = UserAgentMetadata.Builder(metadata)
            .setDevice(userAgent)
            // Blank as without any metadata of ours, or a site could ask for the real ones
            .setPlatformVersion("")
            .setModel("")
            .setArchitecture("")
            .setBitness(UserAgentMetadata.BITNESS_DEFAULT)
        greaseBrands.firstOrNull()?.let {
            builder.setBrandVersionList(greaseBrands).setFullVersion(it.fullVersion)
        }
        WebSettingsCompat.setUserAgentMetadata(settings, builder.build())
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to set user agent metadata" }
    }
}

/** Sets the hints about the device, which are otherwise the real one's: an Android phone or tablet. */
private fun UserAgentMetadata.Builder.setDevice(userAgent: String): UserAgentMetadata.Builder {
    val device = ClientHintDevice.of(userAgent) ?: return this

    setMobile(device.isMobile)
    if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA_FORM_FACTORS)) {
        val formFactor = when {
            device.isMobile -> UserAgentMetadata.FORM_FACTOR_MOBILE
            device.isDesktop -> UserAgentMetadata.FORM_FACTOR_DESKTOP
            else -> UserAgentMetadata.FORM_FACTOR_TABLET
        }
        setFormFactors(listOf(formFactor))
    }
    // The real version and model fit any Android user agent, as Chrome's own hides both ("Android 10; K")
    if (device.platform == ClientHintDevice.ANDROID) return this

    return setPlatform(device.platform)
        .setPlatformVersion(device.platformVersion)
        .setModel("")
        .setArchitecture(if (device.isDesktop) "x86" else "")
        .setBitness(if (device.isDesktop) 64 else UserAgentMetadata.BITNESS_DEFAULT)
}

/**
 * The device a user agent claims to be, with the platform names and versions Chrome uses in its
 * client hints.
 */
internal data class ClientHintDevice(
    val platform: String,
    val platformVersion: String,
    val isMobile: Boolean,
) {
    val isDesktop get() = platform != ANDROID && platform != IOS

    companion object {
        const val ANDROID = "Android"
        const val IOS = "iOS"

        /** Returns null if [userAgent] names no platform. */
        fun of(userAgent: String): ClientHintDevice? {
            // The versions are the ones Chrome's user agent is frozen at on each platform
            val (platform, version) = when {
                // Also says Linux
                "Android" in userAgent -> ANDROID to ""

                // Also says "like Mac OS X"
                IOS_REGEX.containsMatchIn(userAgent) -> IOS to ""

                "Windows" in userAgent -> "Windows" to "10.0.0"

                "Macintosh" in userAgent -> "macOS" to "10.15.7"

                "CrOS" in userAgent -> "Chrome OS" to "14541.0.0"

                "Linux" in userAgent -> "Linux" to ""

                else -> return null
            }
            return ClientHintDevice(platform, version, isMobile = "Mobile" in userAgent)
        }

        private val IOS_REGEX = "iPhone|iPad|iPod".toRegex()
    }
}

/**
 * The brands Chrome [major] sends, as (brand, major version, full version), in Chrome's order. Chromium derives the
 * GREASE brand, its version and the order from the major version (`GenerateBrandVersionList` in
 * components/embedder_support/user_agent_utils.cc), so they can't be the engine's.
 */
internal fun chromeBrandVersions(major: Int, fullVersion: String): List<Triple<String, String, String>> {
    val greaseVersion = GREASED_VERSIONS[major % GREASED_VERSIONS.size]
    val first = GREASEY_CHARS[major % GREASEY_CHARS.size]
    val second = GREASEY_CHARS[(major + 1) % GREASEY_CHARS.size]
    val grease = "Not${first}A${second}Brand"
    val order = BRAND_ORDERS[major % BRAND_ORDERS.size]
    val brands = arrayOfNulls<Triple<String, String, String>>(3)
    brands[order[0]] = Triple(grease, greaseVersion, "$greaseVersion.0.0.0")
    brands[order[1]] = Triple("Chromium", "$major", fullVersion)
    brands[order[2]] = Triple("Google Chrome", "$major", fullVersion)
    return brands.requireNoNulls().toList()
}

// The WebView's own brands, which setNonChromeClientHints drops
private const val WEBVIEW_BRAND = "Android WebView"
private const val CHROMIUM_BRAND = "Chromium"
private val CHROME_VERSION_REGEX = """Chrome/(\d+)(\.[\d.]+)?""".toRegex()
private val GREASEY_CHARS = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
private val GREASED_VERSIONS = listOf("8", "99", "24")
private val BRAND_ORDERS = listOf(
    intArrayOf(0, 1, 2),
    intArrayOf(0, 2, 1),
    intArrayOf(1, 0, 2),
    intArrayOf(1, 2, 0),
    intArrayOf(2, 0, 1),
    intArrayOf(2, 1, 0),
)
// FOX <--
