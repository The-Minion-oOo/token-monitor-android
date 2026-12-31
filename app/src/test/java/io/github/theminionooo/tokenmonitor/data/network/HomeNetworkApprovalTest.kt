package io.github.theminionooo.tokenmonitor.data.network

import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class HomeNetworkApprovalTest {
    private val address = "http://192.168.10.2:17321"
    private val prefixes = listOf("192.168.10.0/24", "192.168.11.0/24")
    private val gateways = listOf("192.168.10.1")
    private val dns = listOf("192.168.10.1", "192.168.11.1")

    @Test fun fingerprintIsStableWhenAndroidReportsTheSameConfigurationInADifferentOrder() {
        val first = homeNetworkFingerprint("wifi", prefixes, gateways, dns, "home")
        val afterReconnect = homeNetworkFingerprint("wifi", prefixes.reversed(), gateways, dns.reversed(), "home")
        assertNotNull(first)
        assertEquals(first, afterReconnect)
    }

    @Test fun fingerprintRequiresEnoughConfigurationAndDistinguishesChangedLinks() {
        val first = homeNetworkFingerprint("wifi", prefixes, gateways, dns, null)
        assertNull(homeNetworkFingerprint("wifi", prefixes, emptyList(), emptyList(), null))
        assertNull(homeNetworkFingerprint("wifi", emptyList(), gateways, dns, null))
        assertNotEquals(first, homeNetworkFingerprint("ethernet", prefixes, gateways, dns, null))
        assertNotEquals(first, homeNetworkFingerprint("wifi", prefixes, listOf("192.168.10.254"), dns, null))
        assertNotEquals(first, homeNetworkFingerprint("wifi", prefixes, gateways, listOf("192.168.11.2"), null))
    }

    @Test fun tailscaleSubnetMustCoverEveryPrivateAnswer() {
        val matching = InetAddress.getByName("192.168.10.2")
        val unmatched = InetAddress.getByName("192.168.11.2")
        val publicAddress = InetAddress.getByName("8.8.8.8")
        assertTrue(coversPrivateSubnet(listOf(matching)) { it == matching })
        assertFalse(coversPrivateSubnet(listOf(matching, unmatched)) { it == matching })
        assertFalse(coversPrivateSubnet(listOf(publicAddress)) { true })
        assertFalse(coversPrivateSubnet(emptyList()) { true })
    }

    @Test fun aSplitDefaultOrOverbroadVpnRouteDoesNotCountAsAPrivateSubnet() {
        assertFalse(isExplicitPrivateSubnet(InetAddress.getByName("128.0.0.0"), 1))
        assertFalse(isExplicitPrivateSubnet(InetAddress.getByName("10.0.0.0"), 7))
        assertFalse(isExplicitPrivateSubnet(InetAddress.getByName("192.168.0.0"), 13))
        assertTrue(isExplicitPrivateSubnet(InetAddress.getByName("192.168.0.0"), 16))
        assertTrue(isExplicitPrivateSubnet(InetAddress.getByName("172.16.0.0"), 12))
        assertTrue(isExplicitPrivateSubnet(InetAddress.getByName("fd00::"), 8))
    }

    @Test fun approvalRequiresBothTheExactAddressAndFingerprint() {
        val saved = HubConnection(address, "test", true, approvedHomeNetworks = mapOf(address to "first"))
        assertTrue(saved.approvesHomeNetwork(address, "first"))
        assertFalse(saved.approvesHomeNetwork(address, "other"))
        assertFalse(saved.approvesHomeNetwork("http://192.168.10.3:17321", "first"))
        assertFalse(saved.copy(approvedHomeNetworks = emptyMap()).approvesHomeNetwork(address, "first"))
    }
}
