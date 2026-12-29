package eu.kanade.presentation.util

import android.content.Context
import androidx.compose.ui.platform.UriHandler
import eu.kanade.tachiyomi.util.system.toast
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.no_app_to_open_link

/**
 * Opens a link and shows a toast when no app on the device can handle it, instead of crashing.
 */
fun UriHandler.openUriCatching(context: Context, uri: String) {
    try {
        openUri(uri)
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "No app can open $uri" }
        context.toast(FXMR.strings.no_app_to_open_link)
    }
}
