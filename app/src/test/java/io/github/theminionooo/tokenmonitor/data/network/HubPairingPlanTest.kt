package io.github.theminionooo.tokenmonitor.data.network

import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfile
import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfiles
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubPairingPlanTest {
    private val tail = "http://100.70.10.5:17324"
    private val home = "http://192.168.1.20:17324"
    private val both = HubConnection(tail, "s", false, home)
    private val homeOnly = HubConnection(home, "s", true, approvedHomeNetworks = mapOf(home to "lan"))

    @Test fun aNewHubIsAddedWithBothAddresses() {
        val plan = planHubPairing(both, SavedHubProfiles())
        assertNull(plan.profile)
        assertEquals(both, plan.connection)
        assertNull("Either address may answer", plan.testAddress)
    }

    @Test fun aHubPairedAtHomeGainsTheTailscaleAddress() {
        val plan = planHubPairing(both, saved(homeOnly))
        assertEquals("0", plan.profile?.id)
        assertEquals(tail, plan.connection.baseUrl)
        assertEquals(home, plan.connection.fallbackUrl)
        assertEquals("The approved home network stays approved", mapOf(home to "lan"), plan.connection.approvedHomeNetworks)
        assertFalse(plan.connection.allowLocalNetwork)
    }

    @Test fun aHubPairedOverTailscaleGainsTheHomeAddress() {
        val plan = planHubPairing(both, saved(HubConnection(tail, "s", false)))
        assertEquals("0", plan.profile?.id)
        assertEquals(tail to home, plan.connection.baseUrl to plan.connection.fallbackUrl)
    }

    @Test fun bothAddressesFollowTheComputer() {
        val movedHome = planHubPairing(both, saved(HubConnection(tail, "s", false, "http://192.168.1.9:17324")))
        assertEquals(tail to home, movedHome.connection.baseUrl to movedHome.connection.fallbackUrl)
        val newTailnet = planHubPairing(both, saved(HubConnection("http://100.70.10.9:17324", "s", false, home)))
        assertEquals("0", newTailnet.profile?.id)
        assertEquals(tail to home, newTailnet.connection.baseUrl to newTailnet.connection.fallbackUrl)
    }

    @Test fun aNewSecretNeedsTheHomeNetworkApprovedAgain() {
        val old = HubConnection(tail, "old", false, home, approvedHomeNetworks = mapOf(home to "lan"))
        val plan = planHubPairing(both, saved(old))
        assertEquals("s", plan.connection.secret)
        assertTrue(plan.connection.approvedHomeNetworks.isEmpty())
    }

    @Test fun anotherHubAtTheSameHomeAddressIsNotReplaced() {
        assertNull(planHubPairing(both, saved(homeOnly.copy(secret = "other"))).profile)
        // The computer behind an internet address keeps that address and its entry.
        assertNull(planHubPairing(both, saved(HubConnection("https://hub.example.org", "s", false, home, allowPublicHttps = true))).profile)
    }

    @Test fun theOpenHubIsPreferredWhenSeveralMatch() {
        val profiles = saved(homeOnly, homeOnly).copy(activeId = "1")
        assertEquals("1", planHubPairing(both, profiles).profile?.id)
    }

    @Test fun aCodeWithOneAddressWorksAsBefore() {
        val rescanned = planHubPairing(HubConnection(tail, "new", false), saved(HubConnection(tail, "s", false, home)))
        assertEquals("0", rescanned.profile?.id)
        assertEquals("new", rescanned.connection.secret)
        assertEquals("The saved home address stays", home, rescanned.connection.fallbackUrl)
        assertEquals("Only the scanned address is checked", tail, rescanned.testAddress)

        val scannedHome = planHubPairing(HubConnection(home, "s", true), saved(both))
        assertEquals("0", scannedHome.profile?.id)
        assertEquals("The Tailscale address stays the main one", tail, scannedHome.connection.baseUrl)
        assertEquals(home, scannedHome.testAddress)

        assertNull(planHubPairing(HubConnection(home, "s", true), SavedHubProfiles()).profile)
    }

    private fun saved(vararg connections: HubConnection) =
        SavedHubProfiles("0", connections.mapIndexed { i, connection -> SavedHubProfile("$i", "Hub $i", connection) })
}
