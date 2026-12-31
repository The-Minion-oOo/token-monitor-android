package io.github.theminionooo.tokenmonitor.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.os.Build
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import io.github.theminionooo.tokenmonitor.ui.appText
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest

internal val homeNetworkApprovalMessage: String
    get() = appText(R.string.home_network_approval_required, "Open Token Monitor and confirm this home network.")

internal class HomeNetworkApprovalRequired : HubApiException(0, homeNetworkApprovalMessage)

internal class HubNetworkChanged : HubApiException(
    0, appText(R.string.home_network_changed, "The network changed. Try again."),
)

internal data class HomeLan(val network: Network, val fingerprint: String)

/** A local configuration match reduces accidental use of a saved HTTP address on other networks. */
internal class HomeNetworkApproval(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    fun candidate(url: String): HomeLan? = route(url)?.lan

    fun requireNetwork(connection: HubConnection, confirmed: HomeLan?): Network {
        val route = route(connection.baseUrl, connection.approvedHomeNetworks[connection.baseUrl])
            ?: throw HubApiException(0, HubRouteGuard.unavailableMessage(listOf(connection.baseUrl), PhoneNetworks(false, false)))
        route.vpn?.let {
            if (confirmed != null) throw HubNetworkChanged()
            return it
        }
        val lan = route.lan ?: throw HomeNetworkApprovalRequired()
        if (confirmed != null && confirmed != lan) throw HubNetworkChanged()
        if (!connection.approvesHomeNetwork(connection.baseUrl, lan.fingerprint)) throw HomeNetworkApprovalRequired()
        return lan.network
    }

    private data class Link(val network: Network, val caps: NetworkCapabilities, val properties: LinkProperties)
    private data class Route(val lan: HomeLan? = null, val vpn: Network? = null)

    private fun route(url: String, approvedFingerprint: String? = null): Route? {
        val cm = manager ?: return null
        val host = runCatching { URI(HubAddressValidator.normalize(url)).host }.getOrNull() ?: return null
        val address = host.takeIf { it.all { char -> char == '.' || char in '0'..'9' } }
            ?.let { runCatching { InetAddress.getByName(it) }.getOrNull() as? Inet4Address }
        return runCatching {
            @Suppress("DEPRECATION") // Include physical links when a VPN is the default network.
            val links = cm.allNetworks.mapNotNull { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@mapNotNull null
                val properties = cm.getLinkProperties(network) ?: return@mapNotNull null
                Link(network, caps, properties)
            }
            val physical = links.filter {
                !it.caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    (it.caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        it.caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            }
            val vpn = links.firstOrNull {
                it.caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    it.properties.linkAddresses.any { address -> HubRouteGuard.isTailscale(address.address) }
            }
            val vpnAnswers = if (vpn == null) emptyList() else if (address != null) listOf(address) else {
                runCatching { vpn.network.getAllByName(host).toList() }.getOrDefault(emptyList())
            }
            val destinations = if (address != null) listOf(address) else vpnAnswers.takeIf { answers ->
                answers.all(HubRouteGuard::isPrivate)
            }.orEmpty()
            val onLink = if (destinations.isEmpty()) physical else physical.filter { link ->
                destinations.any { destination -> link.properties.routes.any { it.isDirectRoute() && it.matches(destination) } }
            }
            // A default VPN route alone cannot claim a private subnet behind the home gateway.
            if (onLink.isEmpty() && vpn != null && coversPrivateSubnet(vpnAnswers) { destination ->
                vpn.properties.routes.any { it.isPrivateSubnetRoute() && it.matches(destination) }
            }) return Route(vpn = vpn.network)
            val candidates = onLink.ifEmpty { physical }
            if (candidates.isEmpty()) return null
            val choices = candidates.mapNotNull { selected -> fingerprint(selected)?.let { HomeLan(selected.network, it) } }
            val matching = choices.filter { it.fingerprint == approvedFingerprint }
            Route(lan = matching.singleOrNull() ?: choices.firstOrNull { it.network == cm.activeNetwork } ?: choices.singleOrNull())
        }.getOrNull()
    }

    // Android 8 and 9 can represent a direct route with an unspecified gateway.
    private fun RouteInfo.isDirectRoute(): Boolean = !isDefaultRoute && gateway?.isAnyLocalAddress != false

    private fun RouteInfo.isPrivateSubnetRoute(): Boolean =
        (Build.VERSION.SDK_INT < 33 || type == RouteInfo.RTN_UNICAST) &&
            isExplicitPrivateSubnet(destination.address, destination.prefixLength)

    private fun fingerprint(link: Link): String? {
        val properties = link.properties
        val prefixes = properties.routes.filter {
            it.isDirectRoute() && it.destination.address is Inet4Address && it.destination.prefixLength < 32
        }.map { it.destination.toString() }
        val gateways = properties.routes.filter { it.isDefaultRoute }.mapNotNull { (it.gateway as? Inet4Address)?.hostAddress }
        val dns = properties.dnsServers.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
        val medium = if (link.caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "wifi" else "ethernet"
        return homeNetworkFingerprint(medium, prefixes, gateways, dns, properties.domains)
    }
}

internal fun HubConnection.approvesHomeNetwork(url: String, fingerprint: String): Boolean =
    approvedHomeNetworks[url] == fingerprint

internal fun homeNetworkFingerprint(
    medium: String,
    prefixes: List<String>,
    gateways: List<String>,
    dns: List<String>,
    domains: String?,
): String? {
    if (prefixes.isEmpty() || (gateways.isEmpty() && dns.isEmpty())) return null
    val fields = listOf("v1", medium, prefixes.toSortedSet().joinToString(), gateways.toSortedSet().joinToString(),
        dns.toSortedSet().joinToString(), domains.orEmpty().trim())
    val bytes = MessageDigest.getInstance("SHA-256").digest(fields.joinToString("\n").toByteArray())
    return buildString(bytes.size * 2) {
        val digits = "0123456789abcdef"
        for (byte in bytes) {
            append(digits[byte.toInt() ushr 4 and 0xf])
            append(digits[byte.toInt() and 0xf])
        }
    }
}

internal fun coversPrivateSubnet(addresses: List<InetAddress>, hasExplicitRoute: (InetAddress) -> Boolean): Boolean =
    addresses.isNotEmpty() && addresses.all { HubRouteGuard.isPrivate(it) && hasExplicitRoute(it) }

/** Entire prefix must be in a private range. This also excludes split default routes. */
internal fun isExplicitPrivateSubnet(base: InetAddress, prefixLength: Int): Boolean {
    if (!HubRouteGuard.isPrivate(base)) return false
    val minimumLength = when (base) {
        is Inet4Address -> when (base.address[0].toInt() and 0xff) {
            10 -> 8
            172 -> 12
            else -> 16
        }
        is Inet6Address -> if (base.isLinkLocalAddress || base.isSiteLocalAddress) 10 else 7
        else -> return false
    }
    return prefixLength >= minimumLength
}
