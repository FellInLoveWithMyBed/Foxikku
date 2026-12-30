// FOX --> Chromecast: address of the phone on the local network
package eu.kanade.tachiyomi.ui.player.cast

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.net.Inet4Address
import java.net.NetworkInterface

internal object CastNetwork {
    /** The phone's IPv4 address on the local network, or null when it has none. */
    fun localIpv4(): String? = try {
        NetworkInterface.getNetworkInterfaces()
            ?.toList()
            ?.filter { it.isUp && !it.isLoopback }
            ?.flatMap { it.inetAddresses.toList() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Could not read the local network address" }
        null
    }
}
// FOX <--
