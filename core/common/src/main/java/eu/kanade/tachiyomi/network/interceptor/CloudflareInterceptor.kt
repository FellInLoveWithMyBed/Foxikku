package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.network.AndroidCookieJar
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.isOutdated
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.DelicateCoroutinesApi
import logcat.LogPriority
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.information_cloudflare_bypass_failure
import tachiyomi.i18n.information_webview_outdated
import tachiyomi.i18n.information_webview_required
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class CloudflareInterceptor(
    private val context: Context,
    private val cookieManager: AndroidCookieJar,
    defaultUserAgentProvider: () -> String,
) : WebViewInterceptor(context, defaultUserAgentProvider) {

    private val executor = ContextCompat.getMainExecutor(context)

    private val resolvedUserAgentProvider = defaultUserAgentProvider

    // FOX --> ported from Komikku and Anikku, 26 Dec 2026
    // Requests to a host share its lock while a challenge is solved under it alone, so concurrent requests wait for
    // one WebView instead of each opening their own
    private val hostLocks = ConcurrentHashMap<String, ReentrantReadWriteLock>()

    // How many times a challenge was solved, or failed, for each host. Only changed under the host's write lock.
    private val solveAttempts = ConcurrentHashMap<String, Int>()

    // Which of a host's attempts was the last for each site it redirects to, as one for another site says nothing about
    // this one's challenge. The same host if it didn't redirect.
    private val lastAttempts = ConcurrentHashMap<Pair<String, String>, Int>()

    // Hosts whose challenge refused the source's user agent but passed with an Android one, which their next challenge
    // is solved with right away
    private val androidUserAgentHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * The Android Chrome user agent that the WebView really is. A WebView can only be built on the main thread, so this
     * asks for it there and uses the default user agent if that fails.
     */
    private val androidUserAgent: String by lazy {
        val latch = CountDownLatch(1)
        var userAgent = ""
        executor.execute {
            userAgent = runCatching { WebViewUtil.getInferredUserAgent(context) }.getOrDefault("")
            latch.countDown()
        }
        latch.awaitFor30Seconds()
        userAgent.ifEmpty { resolvedUserAgentProvider() }
    }
    // FOX <--

    override fun shouldIntercept(response: Response): Boolean {
        // Check if Cloudflare anti-bot is on
        // Checking the cf-mitigated header is the official way to detect a Cloudflare challenge:
        // https://developers.cloudflare.com/cloudflare-challenges/challenge-types/challenge-pages/detect-response/
        // FOX --> ported from Komikku and Anikku
        return response.header("cf-mitigated") == "challenge" ||
            (response.code in ERROR_CODES && response.header("Server") in SERVER_CHECK)
        // FOX <--
    }

    // FOX --> ported from Komikku and Anikku
    override fun intercept(chain: Interceptor.Chain): Response = intercept(chain, isRetry = false)

    private fun intercept(chain: Interceptor.Chain, isRetry: Boolean): Response {
        val request = chain.request()
        val lock = hostLocks.computeIfAbsent(request.url.host) { ReentrantReadWriteLock() }

        val host = request.url.host
        // Only wait here for a solve that is running, and send the request without the lock: a source's interceptor can
        // wait for a request of its own to the same host on another thread, which would never get the write lock while
        // this one held the read lock.
        val (clearanceBefore, attempt) = lock.read { clearance(request.url) to solveAttempts[host] }
        val response = chain.send(request)
        if (!shouldIntercept(response)) return response
        // The site may have redirected the request and challenged it there. That is where it has to be solved, and where
        // the clearance is stored.
        val challenged = response.request
        val clearance = if (challenged.url.origin() == request.url.origin()) {
            clearanceBefore
        } else {
            response.sentClearance()
        }
        val site = host to challenged.url.host
        var isClearedMeanwhile = false

        lock.write {
            // The wait for another request's solve can be long enough for this one to not be needed anymore
            if (chain.call().isCanceled()) {
                response.close()
                throw IOException("Canceled")
            }
            // Another request may have solved the challenge while this one waited
            if (isCleared(challenged.url, clearance)) {
                response.close()
                isClearedMeanwhile = true
            } else {
                // Another request tried to solve it while this one waited and failed, so opening another WebView for
                // the same challenge would only fail again after keeping every request to the host waiting
                if ((lastAttempts[site] ?: 0) > (attempt ?: 0)) {
                    response.close()
                    throw IOException(context.stringResource(MR.strings.information_cloudflare_bypass_failure))
                }
                if (!prepareWebView()) return response
                try {
                    solve(challenged, response, clearance, request)
                } finally {
                    lastAttempts[site] = solveAttempts.merge(host, 1, Int::plus)!!
                }
            }
        }

        // Solve the challenge after all if the new clearance doesn't work either
        if (isClearedMeanwhile && !isRetry) return intercept(chain, isRetry = true)
        return chain.send(request)
    }

    override fun intercept(chain: Interceptor.Chain, request: Request, response: Response): Response {
        solve(response.request, response, clearance(response.request.url), request)
        return chain.send(request)
    }
    // FOX <--

    @OptIn(DelicateCoroutinesApi::class)
    private fun prepareWebView(): Boolean {
        if (!WebViewUtil.supportsWebView(context)) {
            launchUI {
                context.toast(MR.strings.information_webview_required, Toast.LENGTH_LONG)
            }
            return false
        }
        return true
    }

    // FOX --> ported from Komikku and Anikku

    /** Sends the [request], and again with an Android user agent if the clearance may only work with that one. */
    private fun Interceptor.Chain.send(request: Request): Response = proceed(request) { response ->
        val mayNeedAndroid = shouldIntercept(response) &&
            mayNeedAndroidUserAgent(request.header("User-Agent"), clearance(response.request.url))
        if (mayNeedAndroid) androidUserAgent else null
    }
    // FOX <--

    private fun clearance(url: HttpUrl): String? {
        return cookieManager.get(url).firstOrNull { it.name == "cf_clearance" }?.value
    }

    // FOX --> ported from Komikku and Anikku

    /** The clearance this response's request was sent with, which only the request OkHttp sent over the network has. */
    private fun Response.sentClearance(): String? {
        return networkResponse?.request?.header("Cookie").orEmpty()
            .split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("cf_clearance=") }
            ?.substringAfter("=")
    }
    // FOX <--

    private fun isCleared(url: HttpUrl, previousClearance: String?): Boolean {
        val clearance = clearance(url)
        return !clearance.isNullOrBlank() && clearance != previousClearance
    }

    // FOX --> ported from Komikku and Anikku
    private fun solve(
        request: Request,
        response: Response,
        clearance: String?,
        sourceRequest: Request,
    ) {
        try {
            response.close()
            cookieManager.remove(request.url, COOKIE_NAMES, 0)
            val host = sourceRequest.url.host
            // Cloudflare sees that the WebView isn't the browser that a desktop user agent claims, so the challenge is
            // solved as the Android Chrome the WebView is instead.
            val userAgents = challengeUserAgents(
                source = sourceRequest.header("User-Agent"),
                sent = request.header("User-Agent"),
                android = androidUserAgent,
                isSourceRefused = host in androidUserAgentHosts,
            )
            val hasFallback = userAgents.size > 1
            try {
                resolveWithWebView(request.withUserAgent(userAgents.first()), clearance, hasFallback)
            } catch (e: CloudflareBypassException) {
                androidUserAgentHosts.remove(host)
                if (!e.isRejected || !hasFallback) throw e
                resolveWithWebView(request.withUserAgent(userAgents.last()), clearance, hasFallback = false)
                androidUserAgentHosts.add(host)
            }
        }
        // Because OkHttp's enqueue only handles IOExceptions, wrap the exception so that
        // we don't crash the entire app
        catch (e: CloudflareBypassException) {
            throw IOException(context.stringResource(MR.strings.information_cloudflare_bypass_failure), e)
        } catch (e: Exception) {
            // Throwing it cleared the flag, which whoever runs this thread may still check
            if (e is InterruptedException) Thread.currentThread().interrupt()
            throw IOException(e)
        }
    }
    // FOX <--

    private fun resolveWithWebView(
        originalRequest: Request,
        originalClearance: String?,
        // FOX --> ported from Komikku and Anikku: whether a rejected challenge is solved once more with another user agent
        hasFallback: Boolean,
        // FOX <--
    ) {
        // We need to lock this thread until the WebView finds the challenge solution url, because
        // OkHttp doesn't support asynchronous interceptors.
        val latch = CountDownLatch(1)

        var webview: WebView? = null

        var challengeFound = false
        var cloudflareBypassed = false
        var isRenderProcessGone = false

        val origRequestUrl = originalRequest.url.toString()
        // FOX --> ported from Komikku and Anikku
        // A WebView can only load a page with GET, and loading the url of another method usually reaches an
        // endpoint that answers GET without a challenge to solve. The clearance covers the whole site, so it's
        // earned on the site's root page instead.
        val challengeUrl = if (originalRequest.method == "GET") {
            origRequestUrl
        } else {
            originalRequest.url.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
        }
        val headers = parseHeaders(originalRequest.headers)

        var hasWebViewFailed = false

        // Anything the WebView throws on the main thread, like while it is being updated, would kill the app
        fun executeCatching(block: () -> Unit) = executor.execute {
            try {
                block()
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "WebView failed during Cloudflare bypass" }
                hasWebViewFailed = true
                latch.countDown()
            }
        }
        // FOX <--

        executeCatching {
            webview = createWebView(originalRequest)

            webview?.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    if (isCleared(originalRequest.url, originalClearance)) {
                        cloudflareBypassed = true
                        latch.countDown()
                    }

                    if (url == challengeUrl && !challengeFound) {
                        // The first request didn't return the challenge, abort.
                        latch.countDown()
                    }
                }

                // FOX --> ported from Komikku and Anikku: the challenge page is an HTTP error with a header
                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    if (request?.isForMainFrame == true) {
                        if (errorResponse?.responseHeaders?.get("cf-mitigated") == "challenge") {
                            // Found the Cloudflare challenge page.
                            challengeFound = true
                        } else {
                            // Unlock thread, the challenge wasn't found.
                            latch.countDown()
                        }
                    }
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    // Not handling it kills the app, failing the bypass is enough
                    logcat(LogPriority.ERROR) {
                        "WebView renderer gone during Cloudflare bypass: crashed=${detail.didCrash()}, " +
                            "priority=${detail.rendererPriorityAtExit()}, url=$origRequestUrl"
                    }
                    isRenderProcessGone = true
                    latch.countDown()
                    return true
                }
                // FOX <--
            }

            webview?.loadUrl(challengeUrl, headers)
        }

        // FOX --> ported from Komikku and Anikku: the WebView has to be destroyed even if this thread is interrupted
        val interruption = try {
            latch.awaitFor30Seconds()
            null
        } catch (e: InterruptedException) {
            e
        }
        // FOX <--

        executeCatching {
            // FOX --> ported from Komikku and Anikku: a toast can only be shown from here, it throws on the request's
            // own thread, which has no looper. After a failed setup, only destroy the WebView.
            val isRetried = hasFallback && (challengeFound || !cloudflareBypassed)
            // FOX <--
            // Only destroy can be called on a WebView whose renderer is gone
            if (
                !cloudflareBypassed && !isRenderProcessGone &&
                !hasWebViewFailed && interruption == null && !isRetried &&
                webview?.isOutdated() == true
            ) {
                // Prompt user to update WebView if it seems too outdated
                context.toast(MR.strings.information_webview_outdated, Toast.LENGTH_LONG)
            }

            webview?.run {
                if (!isRenderProcessGone && !hasWebViewFailed) {
                    stopLoading()
                }
            }
        }
        // Apart from the block above, so it runs even if that one throws
        executeCatching { webview?.destroy() }

        if (interruption != null) throw interruption

        // Throw exception if we failed to bypass Cloudflare
        if (!cloudflareBypassed) {
            // FOX --> ported from Komikku and Anikku: the WebView screen may have earned a clearance meanwhile, retry
            // with it rather than remove it
            if (isCleared(originalRequest.url, originalClearance)) return
            // FOX <--
            // A clearance from a failed challenge would only be rejected again
            cookieManager.remove(originalRequest.url, COOKIE_NAMES, 0)
            // FOX --> ported from Komikku and Anikku
            // The challenge page loaded but was not solved, so it is worth solving once more with another user agent
            throw CloudflareBypassException(isRejected = challengeFound)
            // FOX <--
        }
    }
}

// FOX --> ported from Komikku and Anikku
// An origin rule without a port only matches the scheme's default one
private fun HttpUrl.origin(): String {
    return if (port == HttpUrl.defaultPort(scheme)) "$scheme://$host" else "$scheme://$host:$port"
}

/** Whether [userAgent] is of the browser that the WebView really is. */
private fun isAndroidChrome(userAgent: String?): Boolean {
    return userAgent != null && "Android" in userAgent && "Chrome/" in userAgent
}

/**
 * Whether a request that was challenged with the [source]'s user agent may pass with an Android one: there is a
 * [clearance], which only works with the user agent that earned it.
 */
private fun mayNeedAndroidUserAgent(source: String?, clearance: String?): Boolean {
    return !isAndroidChrome(source) && !clearance.isNullOrBlank()
}

/**
 * Returns the user agents to solve a challenge with, in order.
 *
 * @param source the user agent of the source's request.
 * @param sent the one the challenged request was sent with. If it's neither of the others, an interceptor the source
 * added set it after this one ran, and would do so again: a clearance earned with another one wouldn't work.
 */
private fun challengeUserAgents(
    source: String?,
    sent: String?,
    android: String,
    isSourceRefused: Boolean,
): List<String?> = when {
    isAndroidChrome(source) || (sent != source && sent != android) -> listOf(sent)
    isSourceRefused -> listOf(android)
    else -> listOf(source, android)
}

/**
 * Sends the [request], and again with the user agent that [fallbackUserAgent] returns for its response, if any. The
 * request's own user agent goes first because the site may not challenge every page, and may answer another user agent
 * with a page the source can't read.
 */
private fun Interceptor.Chain.proceed(
    request: Request,
    fallbackUserAgent: (Response) -> String?,
): Response {
    val response = proceed(request)
    val userAgent = fallbackUserAgent(response) ?: return response
    // An interceptor the source added runs after this one and replaced the user agent. It would do so again.
    if (response.request.header("User-Agent") != request.header("User-Agent")) return response
    response.close()
    return proceed(request.withUserAgent(userAgent))
}

/** Replaces the user agent, along with the client hints a source set to match its own. */
private fun Request.withUserAgent(userAgent: String?): Request {
    if (userAgent == null || userAgent == header("User-Agent")) return this
    val builder = newBuilder().header("User-Agent", userAgent)
    headers.names()
        .filter { it.startsWith("Sec-CH-UA", ignoreCase = true) }
        .forEach(builder::removeHeader)
    return builder.build()
}
// FOX <--

private val ERROR_CODES = listOf(403, 503)
private val SERVER_CHECK = arrayOf("cloudflare-nginx", "cloudflare")
private val COOKIE_NAMES = listOf("cf_clearance")

private class CloudflareBypassException(
    // FOX --> ported from Komikku and Anikku
    /** Whether Cloudflare refused to let the WebView pass on its own, rather than the solve running out of time. */
    val isRejected: Boolean,
    // FOX <--
) : Exception()
