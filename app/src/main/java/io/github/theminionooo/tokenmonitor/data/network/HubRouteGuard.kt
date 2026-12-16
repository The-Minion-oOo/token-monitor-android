package io.github.theminionooo.tokenmonitor.data.network

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.ui.appText
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * Which kinds of network the phone is on right now. Read from Android on demand, never polled.
 * Missing Android network information cannot authorize a private route.
 */
internal data class PhoneNetworks(val lan: Boolean, val tailscaleVpn: Boolean) {
    companion object {

        internal fun from(facts: List<PhoneNetworkFacts>?): PhoneNetworks = PhoneNetworks(
            lan = facts.orEmpty().any { it.lan && !it.vpn },
            tailscaleVpn = facts.orEmpty().any { it.vpn && it.addresses.any(HubRouteGuard::isTailscale) },
        )

        /** Private IPv4 addresses the phone holds on Wi-Fi or Ethernet, for Find. Mobile data and VPN tunnels are never searched. */
        fun lanAddresses(context: Context): List<String> {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
            return runCatching {
                @Suppress("DEPRECATION") manager.allNetworks.filter { network ->
                    manager.getNetworkCapabilities(network)?.let { it.isLan() && !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true
                }.flatMap { network ->
                    manager.getLinkProperties(network)?.linkAddresses.orEmpty().map { it.address }
                        .filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress }
                }
            }.getOrDefault(emptyList())
        }

    }
}

internal data class PhoneNetworkFacts(val lan: Boolean, val vpn: Boolean, val addresses: List<InetAddress>)

private fun NetworkCapabilities.isLan() =
    hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)

/** LAN consent applies only to the Android network the user confirmed during this process. */
internal object HubNetworkTrust {
    @Volatile private var approvedLan: Network? = null
    private var observingLoss = false

    @Synchronized
    fun forgetApproval() { approvedLan = null }

    @Synchronized
    fun approveCurrentLan(context: Context, expected: Network): Boolean {
        val candidate = read(context).lanCandidate ?: return false
        if (candidate != expected) return false
        if (!observingLoss) {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val request = android.net.NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) {
                    synchronized(HubNetworkTrust) {
                        if (approvedLan == network) approvedLan = null
                    }
                }
            }
            if (runCatching { manager.registerNetworkCallback(request, callback) }.isFailure) return false
            observingLoss = true
        }
        approvedLan = candidate
        return true
    }

    fun read(context: Context): HubRouteNetworks {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return HubRouteNetworks()
        return runCatching {
            @Suppress("DEPRECATION")
            val networks = manager.allNetworks.mapNotNull { network ->
                manager.getNetworkCapabilities(network)?.let { network to it }
            }
            val lan = networks.filter { (_, caps) -> caps.isLan() && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
                .map { it.first }
            val candidate = manager.activeNetwork?.takeIf { it in lan } ?: lan.singleOrNull()
            val vpn = networks.firstOrNull { (network, caps) ->
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    manager.getLinkProperties(network)?.linkAddresses.orEmpty().any { HubRouteGuard.isTailscale(it.address) }
            }?.first
            HubRouteNetworks(candidate, approvedLan?.takeIf { it in lan }, vpn)
        }.getOrDefault(HubRouteNetworks())
    }
}

internal data class HubRouteNetworks(
    val lanCandidate: Network? = null,
    val trustedLan: Network? = null,
    val tailscale: Network? = null,
) {
    val phoneNetworks get() = PhoneNetworks(lan = trustedLan != null, tailscaleVpn = tailscale != null)

    fun forPrivateRoute(url: String): Network? =
        if (HubAddressValidator.isTailscaleRoute(url)) tailscale else trustedLan ?: tailscale

    fun permitsVerifiedRoute(url: String, verified: Network): Boolean =
        verified == tailscale || (!HubAddressValidator.isTailscaleRoute(url) && verified == trustedLan)

    fun needsLanTrust(url: String): Boolean =
        lanCandidate != null && trustedLan == null && HubAddressValidator.isLocalAddress(url)
}

/**
 * Keeps the Hub secret on the network a saved route belongs to. A Tailscale address is tried only while a
 * Tailscale VPN holds a Tailscale address; an unrelated VPN cannot authorize carrier-grade NAT routes.
 * A home address is tried on an approved physical network or through Tailscale, including a subnet router.
 * Names are resolved first so a hostile DNS answer cannot point a private name at a public host.
 */
internal object HubRouteGuard {
    private val privateNameMessage: String get() = appText(R.string.ui_r2_name_not_private, "The Hub name did not resolve to a private address, so the secret was not sent.")

    fun usable(url: String, networks: PhoneNetworks): Boolean = when {
        HubAddressValidator.isTailscaleRoute(url) -> networks.tailscaleVpn
        HubAddressValidator.isLocalAddress(url) -> networks.lan || networks.tailscaleVpn
        else -> true
    }

    fun needsPairingLanConfirmation(primary: String, fallback: String, networks: PhoneNetworks, lanAvailable: Boolean): Boolean {
        if (!lanAvailable || networks.lan) return false
        return HubAddressValidator.isLocalAddress(primary) || HubAddressValidator.isLocalAddress(fallback)
    }

    /** Why none of [routes] can be tried on [networks]. */
    fun unavailableMessage(routes: List<String>, networks: PhoneNetworks): String {
        val tailscaleOff = routes.any(HubAddressValidator::isTailscaleRoute) && !networks.tailscaleVpn
        val offLan = routes.any(HubAddressValidator::isLocalAddress) && !networks.lan && !networks.tailscaleVpn
        return when {
            tailscaleOff && offLan -> appText(R.string.ui_r2_tailscale_off_no_wifi, "Tailscale is off and this phone is not on Wi-Fi, so neither Hub address can be reached.")
            tailscaleOff -> appText(R.string.ui_r2_tailscale_not_connected, "Tailscale is not connected on this phone. Turn it on to reach the Hub.")
            else -> appText(R.string.ui_r2_not_on_wifi, "This phone is not on Wi-Fi, so the home Hub address is not tried.")
        }
    }

    /** Throws before any request when [url] cannot be used on [networks] or its name resolves outside the route's range. */
    fun require(url: String, networks: PhoneNetworks, allowPublicHttps: Boolean = false, resolve: (String) -> List<InetAddress> = ::resolveAll) {
        val validation = HubAddressValidator.validate(url, "route-check", true, allowPublicHttps)
        if (validation is HubAddressValidation.Rejected) throw HubApiException(0, validation.reason)
        if (!usable(url, networks)) throw HubApiException(0, unavailableMessage(listOf(url), networks))
        val host = runCatching { URI(url).host }.getOrNull()?.trim('[', ']')?.lowercase()
            ?: throw HubApiException(0, privateNameMessage)
        if (isLiteral(host)) return
        val tailscale = HubAddressValidator.isTailscaleRoute(url)
        if (!tailscale && !HubAddressValidator.isLocalAddress(url)) return
        val addresses = runCatching { resolve(host) }.getOrNull().orEmpty()
        if (addresses.isEmpty() || addresses.any { if (tailscale) !isTailscale(it) else !isPrivate(it) }) {
            throw HubApiException(0, privateNameMessage)
        }
    }

    private fun resolveAll(host: String): List<InetAddress> = InetAddress.getAllByName(host).toList()

    private fun isLiteral(host: String) = ':' in host || host.split('.').let { parts -> parts.size == 4 && parts.all { it.toIntOrNull() != null } }

    internal fun isTailscale(address: InetAddress): Boolean {
        val bytes = address.address.map { it.toInt() and 0xff }
        return when (address) {
            is Inet4Address -> bytes[0] == 100 && bytes[1] in 64..127
            is Inet6Address -> bytes.take(6) == listOf(0xfd, 0x7a, 0x11, 0x5c, 0xa1, 0xe0)
            else -> false
        }
    }

    internal fun isPrivate(address: InetAddress): Boolean = when (address) {
        is Inet4Address -> address.isSiteLocalAddress || address.isLinkLocalAddress
        is Inet6Address -> (address.address[0].toInt() and 0xfe) == 0xfc ||
            address.isSiteLocalAddress || address.isLinkLocalAddress
        else -> false
    }
}
