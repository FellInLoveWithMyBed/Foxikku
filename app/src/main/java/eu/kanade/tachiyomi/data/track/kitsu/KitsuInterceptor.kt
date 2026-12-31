package eu.kanade.tachiyomi.data.track.kitsu

import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.track.kitsu.dto.KitsuOAuth
import eu.kanade.tachiyomi.data.track.kitsu.dto.isExpired
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.Response
import uy.kohesive.injekt.injectLazy
import java.io.IOException

class KitsuInterceptor(private val kitsu: Kitsu) : Interceptor {

    private val json: Json by injectLazy()

    /**
     * OAuth object used for authenticated requests.
     */
    private var oauth: KitsuOAuth? = kitsu.restoreToken()

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val currAuth = getAuth(chain)

        // Add the authorization header to the original request.
        val authRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer ${currAuth.accessToken}")
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/vnd.api+json")
            .header("Content-Type", "application/vnd.api+json")
            .build()

        return chain.proceed(authRequest)
    }

    /**
     * Returns a valid token. An expired token is refreshed once, guarded by a lock so parallel
     * requests do not rotate the same refresh token twice. When the refresh fails the session is
     * cleared and an error is thrown, so the user sees that the login expired and can log in again
     * (Ranger round 6 M2).
     */
    private fun getAuth(chain: Interceptor.Chain): KitsuOAuth = synchronized(this) {
        val currAuth = oauth ?: throw IOException("Not authenticated with Kitsu")
        if (!currAuth.isExpired()) {
            return@synchronized currAuth
        }

        val refreshToken = currAuth.refreshToken
        if (refreshToken.isNullOrEmpty()) {
            kitsu.logout()
            throw IOException("Kitsu: Login has expired")
        }

        val refreshRequest = KitsuApi.refreshTokenRequest(refreshToken).newBuilder()
            .header("User-Agent", USER_AGENT)
            .build()
        val response = try {
            chain.proceed(refreshRequest)
        } catch (e: IOException) {
            throw IOException("Kitsu: Failed to refresh account token", e)
        }

        val newOauth = response.use {
            if (!it.isSuccessful) {
                if (it.code == 400 || it.code == 401) {
                    kitsu.logout()
                    throw IOException("Kitsu: Login has expired")
                }
                throw IOException("Kitsu: Failed to refresh account token: ${it.code}")
            }
            try {
                json.decodeFromString<KitsuOAuth>(it.body.string())
            } catch (e: Exception) {
                throw IOException("Kitsu: Failed to refresh account token", e)
            }
        }

        newAuth(newOauth)
        oauth ?: throw IOException("Kitsu: Login has expired")
    }

    fun newAuth(oauth: KitsuOAuth?) {
        this.oauth = oauth
        kitsu.saveToken(oauth)
    }

    companion object {
        private val USER_AGENT = "Aniyomi v${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})"
    }
}
