package io.github.theminionooo.tokenmonitor.data.network

import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfile
import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfiles
import io.github.theminionooo.tokenmonitor.domain.HubConnection

/** What a scanned code changes: the saved Hub it belongs to, or null for a new one, and the pairing to verify. */
internal class HubPairingPlan(
    val connection: HubConnection,
    val profile: SavedHubProfile? = null,
    /** The only address that may answer for this pairing. Null tries the main address and then the home one. */
    val testAddress: String? = null,
)

/** [scanned] is already validated. A code never adds a second entry for a Hub this phone can recognize. */
internal fun planHubPairing(scanned: HubConnection, saved: SavedHubProfiles): HubPairingPlan {
    val home = scanned.fallbackUrl
    fun SavedHubProfile.mainAddress() = canonicalAddress(connection.baseUrl, connection.secret)
    fun SavedHubProfile.homeAddress() = connection.fallbackUrl?.let { canonicalAddress(it, connection.secret) }
    fun first(matches: List<SavedHubProfile>) = matches.firstOrNull { it.id == saved.activeId } ?: matches.firstOrNull()

    first(saved.entries.filter { it.mainAddress() == scanned.baseUrl })?.let { direct ->
        val known = direct.connection
        return HubPairingPlan(known.copy(
            baseUrl = scanned.baseUrl,
            secret = scanned.secret,
            fallbackUrl = home ?: known.fallbackUrl,
            allowLocalNetwork = known.allowLocalNetwork || scanned.allowLocalNetwork,
            allowPublicHttps = known.allowPublicHttps || scanned.allowPublicHttps,
            // As everywhere else, a new secret is only sent on a home network after that was approved again.
            approvedHomeNetworks = if (known.secret == scanned.secret) known.approvedHomeNetworks else emptyMap(),
        ), direct, scanned.baseUrl.takeIf { home == null })
    }

    // Home addresses repeat from one network to the next, so the secret has to match too.
    val sameSecret = saved.entries.filter { it.connection.secret == scanned.secret }
    if (home != null) {
        // An internet address stays the main one. Such a Hub keeps its own entry.
        first(sameSecret.filter {
            (HubAddressValidator.isLocalAddress(it.connection.baseUrl) || HubAddressValidator.isTailscaleRoute(it.connection.baseUrl)) &&
                (it.mainAddress() == home || it.homeAddress() == home)
        })?.let { known ->
            return HubPairingPlan(known.connection.copy(baseUrl = scanned.baseUrl, fallbackUrl = home,
                allowLocalNetwork = scanned.allowLocalNetwork), known)
        }
    } else {
        // A configured fallback is a known alternate address only if its credential also matches.
        sameSecret.singleOrNull { it.homeAddress() == scanned.baseUrl }?.let { known ->
            return HubPairingPlan(known.connection.copy(fallbackUrl = scanned.baseUrl), known, scanned.baseUrl)
        }
    }
    return HubPairingPlan(scanned)
}

private fun canonicalAddress(url: String, secret: String): String? =
    (HubAddressValidator.validate(url, secret, true, true) as? HubAddressValidation.Allowed)?.connection?.baseUrl
