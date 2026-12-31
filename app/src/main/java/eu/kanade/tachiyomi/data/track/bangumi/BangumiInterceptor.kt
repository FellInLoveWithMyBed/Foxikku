package eu.kanade.tachiyomi.data.track.bangumi

import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.track.bangumi.dto.BGMOAuth
import eu.kanade.tachiyomi.data.track.bangumi.dto.isExpired
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.Response
import uy.kohesive.injekt.injectLazy
import java.io.IOException

class BangumiInterceptor(private val bangumi: Bangumi) : Interceptor {

    private val json: Json by injectLazy()

    /**
     * OAuth object used for authenticated requests.
     */
    private var oauth: BGMOAuth? = bangumi.restoreToken()

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val currAuth = getAuth(chain)

        return originalRequest.newBuilder()
            .header("User-Agent", USER_AGENT)
            .header("Authorization", "Bearer ${currAuth.accessToken}")
            .build()
            .let(chain::proceed)
    }

    /**
     * Returns a valid token. An expired token is refreshed once, guarded by a lock so parallel
     * requests do not rotate the same refresh token twice. When the refresh fails the session is
     * cleared and an error is thrown, so the user sees that the login expired and can log in again
     * (Ranger round 7 M1).
     */
    private fun getAuth(chain: Interceptor.Chain): BGMOAuth = synchronized(this) {
        val currAuth = oauth ?: throw IOException("Not authenticated with Bangumi")
        if (!currAuth.isExpired()) {
            return@synchronized currAuth
        }

        val refreshToken = currAuth.refreshToken
        if (refreshToken.isNullOrEmpty()) {
            bangumi.logout()
            throw IOException("Bangumi: Login has expired")
        }

        // Bangumi requires the developer User-Agent on the token endpoint too.
        val refreshRequest = BangumiApi.refreshTokenRequest(refreshToken).newBuilder()
            .header("User-Agent", USER_AGENT)
            .build()
        val response = try {
            chain.proceed(refreshRequest)
        } catch (e: IOException) {
            throw IOException("Bangumi: Failed to refresh account token", e)
        }

        val newOauth = response.use {
            if (!it.isSuccessful) {
                if (it.code == 400 || it.code == 401) {
                    bangumi.logout()
                    throw IOException("Bangumi: Login has expired")
                }
                throw IOException("Bangumi: Failed to refresh account token: ${it.code}")
            }
            try {
                json.decodeFromString<BGMOAuth>(it.body.string())
            } catch (e: Exception) {
                throw IOException("Bangumi: Failed to refresh account token", e)
            }
        }

        newAuth(newOauth)
        oauth ?: throw IOException("Bangumi: Login has expired")
    }

    fun newAuth(oauth: BGMOAuth?) {
        this.oauth = if (oauth == null) {
            null
        } else {
            // Bangumi does not send created_at or user_id on refresh: stamp the local time and
            // keep the known user id, then save this normalized token (not the raw response).
            BGMOAuth(
                oauth.accessToken,
                oauth.tokenType,
                System.currentTimeMillis() / 1000,
                oauth.expiresIn,
                oauth.refreshToken,
                this.oauth?.userId,
            )
        }

        bangumi.saveToken(this.oauth)
    }

    companion object {
        private val USER_AGENT =
            "jmir1/Aniyomi/v${BuildConfig.VERSION_NAME} (Android) (https://github.com/aniyomiorg/aniyomi)"
    }
}
