// FOX --> Discord Rich Presence, ported from Anikku (Apache-2.0)
package eu.kanade.tachiyomi.data.connections

import androidx.annotation.CallSuper
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import okhttp3.OkHttpClient
import uy.kohesive.injekt.injectLazy

abstract class ConnectionsService(val id: Long) {

    val connectionsPreferences: ConnectionsPreferences by injectLazy()
    private val networkService: NetworkHelper by injectLazy()

    open val client: OkHttpClient
        get() = networkService.client

    // Name of the connection service to display
    abstract fun nameStrRes(): StringResource

    @DrawableRes
    abstract fun getLogo(): Int

    @ColorInt
    abstract fun getLogoColor(): Int

    @CallSuper
    open fun logout() {
        connectionsPreferences.setConnectionsCredentials(this, "", "")
        connectionsPreferences.connectionsToken(this).set("")
    }

    abstract suspend fun login(username: String, password: String)

    fun getUsername() = connectionsPreferences.connectionsUsername(this).get()

    fun getPassword() = connectionsPreferences.connectionsPassword(this).get()

    fun saveCredentials(username: String, password: String) {
        connectionsPreferences.setConnectionsCredentials(this, username, password)
    }

    /**
     * Returns true if the service is considered logged in.
     * For token-based services, override this property to check for token presence.
     */
    open val isLogged: Boolean
        get() = getUsername().isNotEmpty() && getPassword().isNotEmpty()

    open val isLoggedInFlow: Flow<Boolean> by lazy {
        combine(
            connectionsPreferences.connectionsUsername(this).changes(),
            connectionsPreferences.connectionsPassword(this).changes(),
        ) { username, password ->
            username.isNotEmpty() && password.isNotEmpty()
        }
    }

    /**
     * Override this method in token-based services to retrieve the token.
     */
    protected open fun getToken(): String = ""
}
// FOX <--
