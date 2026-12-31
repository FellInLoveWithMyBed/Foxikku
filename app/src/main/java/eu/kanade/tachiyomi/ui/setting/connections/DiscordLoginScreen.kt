// FOX --> Discord login, ported from Anikku (Apache-2.0)
// Original library from https://github.com/dead8309/KizzyRPC (Thank you)
package eu.kanade.tachiyomi.ui.setting.connections

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.kevinnzou.web.AccompanistWebViewClient
import com.kevinnzou.web.LoadingState
import com.kevinnzou.web.WebView
import com.kevinnzou.web.rememberWebViewNavigator
import com.kevinnzou.web.rememberWebViewState
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.connections.ConnectionsManager
import eu.kanade.tachiyomi.data.connections.discord.DiscordAccount
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import logcat.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.connections_discord
import tachiyomi.i18n.fox.login_failed
import tachiyomi.i18n.login_success
import tachiyomi.i18n.login_title
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

private const val DISCORD_DOMAIN = "https://discord.com"
private const val DISCORD_LOGIN_URL = "$DISCORD_DOMAIN/login"
private const val DISCORD_USER_API_URL = "$DISCORD_DOMAIN/api/v10/users/@me"
private const val TOKEN_READ_ATTEMPTS = 10

/**
 * Reads the account token from the Discord page. The origin is checked in the page itself,
 * and the app reads the result, so a page can't hand over its own token.
 */
private const val JS_READ_TOKEN = """
(function() {
    if (window.location.origin !== "$DISCORD_DOMAIN") return null;
    var frame = null;
    try {
        var storage = window.localStorage;
        if (!storage) {
            frame = document.createElement("iframe");
            document.body.appendChild(frame);
            storage = frame.contentWindow.localStorage;
        }
        var token = JSON.parse(storage.getItem("token"));
        return typeof token === "string" ? token : null;
    } catch (e) {
        return null;
    } finally {
        if (frame) frame.remove();
    }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
class DiscordLoginScreen : Screen() {

    @Composable
    override fun Content() {
        val state = rememberWebViewState(url = DISCORD_LOGIN_URL)
        val navigator = LocalNavigator.currentOrThrow
        val webViewNavigator = rememberWebViewNavigator()
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        val webViewClient = remember {
            object : AccompanistWebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null && (url.contains("/channels/@me") || url.contains("/app"))) {
                        scope.launch {
                            val token = view.awaitDiscordToken() ?: return@launch
                            login(token, context.applicationContext)
                            view.loadUrl("about:blank")
                            if (navigator.lastItem == this@DiscordLoginScreen) navigator.pop()
                        }
                    }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean = false
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(
                        MR.strings.login_title,
                        stringResource(FXMR.strings.connections_discord),
                    ),
                    navigateUp = { navigator.pop() },
                )
            },
        ) { contentPadding ->
            WebView(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                navigator = webViewNavigator,
                onCreated = { webView ->
                    webView.settings.javaScriptEnabled = true
                },
                client = webViewClient,
            )

            val loadingState = state.loadingState
            if (loadingState is LoadingState.Initializing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth(),
                )
            } else if (loadingState is LoadingState.Loading) {
                LinearProgressIndicator(
                    progress = { loadingState.progress },
                    modifier = Modifier
                        .fillMaxWidth(),
                )
            }
        }
    }

    /** Discord may store the token a moment after its page has loaded. */
    private suspend fun WebView.awaitDiscordToken(): String? {
        repeat(TOKEN_READ_ATTEMPTS) {
            val result = suspendCancellableCoroutine { continuation ->
                evaluateJavascript(JS_READ_TOKEN) { continuation.resume(it) }
            }
            Json.decodeFromString<String?>(result)?.takeIf { it.isNotBlank() }?.let { return it }
            delay(1.seconds)
        }
        return null
    }

    // FOX --> runs in the caller scope, so leaving the screen cancels the login
    private suspend fun login(token: String, context: Context) {
        val connectionsManager: ConnectionsManager by lazy { Injekt.get() }
        val connectionsPreferences: ConnectionsPreferences by lazy { Injekt.get() }
        val networkHelper: NetworkHelper by lazy { Injekt.get() }
        val json: Json by lazy { Injekt.get<Json>() }

        withContext(Dispatchers.IO) {
            try {
                networkHelper.client.newCall(
                    okhttp3.Request.Builder()
                        .url(DISCORD_USER_API_URL)
                        .addHeader("Authorization", token)
                        .build(),
                ).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Discord answered ${response.code}")
                    }
                    val account = json.decodeFromString<DiscordAccount>(response.body.string())
                        .copy(token = token, isActive = true)
                    // The screen may have closed while the request was running.
                    ensureActive()
                    connectionsManager.discord.addAccount(account)
                    connectionsPreferences.connectionsToken(connectionsManager.discord).set(token)
                    connectionsPreferences.setConnectionsCredentials(
                        connectionsManager.discord,
                        "Discord",
                        "Logged In",
                    )
                    withContext(Dispatchers.Main) {
                        connectionsManager.discord.restartRichPresence(context)
                        context.toast(MR.strings.login_success)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR) { "Discord login error: ${e.message}" }
                withContext(Dispatchers.Main) {
                    context.toast(FXMR.strings.login_failed)
                }
            }
        }
    }
    // FOX <--
}
// FOX <--
