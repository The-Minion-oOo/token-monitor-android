package io.github.theminionooo.tokenmonitor.domain

import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AllTimeProjectsTest {
    private val revision = "a".repeat(64)
    private fun stats(second: String = "") = HubProtocolParser.decodeStats("""{"projectsIncomplete":true,"allTimeProjectRevisions":{"big":"$revision","odd":"nope"},
        "periods":{"allTime":{"totalTokens":50,"projects":{"app":{"label":"App","tokens":10,"costUsd":1,"clients":{"codex":10}}}}},
        "devices":[{"deviceId":"small"},{"deviceId":"big","allTimeProjectsOmitted":true}$second]}""")

    @Test fun `paged projects join the Hub's own list`() {
        val stats = stats()
        assertEquals(listOf(ProjectPublication("big", revision)), stats.projectPublications())
        assertFalse(stats.allTimeProjects(emptyMap()).complete)
        assertEquals(3, HubProtocolParser.decodeProjectPageCount("""{"revision":"$revision","pageCount":3}""", revision))
        assertNull(HubProtocolParser.decodeProjectPageCount("""{"revision":"$revision","pageCount":3}""", "b".repeat(64)))
        assertNull(HubProtocolParser.decodeProjectPageCount("""{"revision":"$revision","pageCount":900}""", revision))
        val rows = HubProtocolParser.decodeProjectPage("""{"rows":[["app",{"label":"app","tokens":5,"costUsd":0.5,"clients":{"codex":2,"claude":3},"models":{"m":5}}],["site",{"label":"Site","tokens":7}],["broken"],7]}""")
        val all = stats.allTimeProjects(mapOf("big" to rows))
        assertTrue(all.complete)
        assertEquals(listOf("App" to 15L, "Site" to 7L), all.projects.map { it.label to it.totalTokens })
        assertEquals(mapOf("codex" to 12L, "claude" to 3L), all.projects.first().clients)
        assertEquals(1.5, all.projects.first().costUsd, 1e-9)
    }

    @Test fun `a device the Hub can't list keeps the notice`() {
        val pages = mapOf("big" to emptyList<ProjectUsage>())
        assertFalse(stats(""",{"deviceId":"old","allTimeProjectsIncomplete":true}""").allTimeProjects(pages).complete)
        assertFalse(stats(""",{"deviceId":"off","projectsEnabled":false,"periods":{"allTime":{"totalTokens":4}}}""").allTimeProjects(pages).complete)
        assertFalse("The Hub doesn't say which device", HubProtocolParser.decodeStats("""{"projectsIncomplete":true,"devices":[{"deviceId":"small"}]}""").allTimeProjects(emptyMap()).complete)
        assertTrue(stats(""",{"deviceId":"off","projectsEnabled":false}""").allTimeProjects(pages).complete)
    }

    @Test fun `prepaid credit keeps its expiry and gift part`() {
        val accounts = HubProtocolParser.decodeStats("""{"limits":{"providers":[
            {"provider":"claude","windows":[{"kind":"weekly","usedPercent":5}],"balance":{"amount":42.5,"currency":"usd","tranches":[{"amount":12.5,"expiresAt":"2027-01-05T00:00:00Z"},{"amount":-1},{"amount":30}]}},
            {"provider":"mimo","windows":[{"kind":"billing","label":"Balance","remaining":42}],"balance":{"amount":42,"currency":"CNY","giftBalance":10,"cashBalance":32}},
            {"provider":"codex","balance":{"amount":3,"currency":"USD"}}]}}""").limits.providers
        assertEquals(42.5, accounts[0].credit!!.amount!!, 0.0)
        assertEquals(listOf(12.5 to "2027-01-05T00:00:00Z", 30.0 to ""), accounts[0].credit!!.grants.map { it.amount to it.expiresAt })
        assertEquals("The quota window already shows it", null, accounts[1].credit!!.amount)
        assertEquals(10.0, accounts[1].credit!!.gift!!, 0.0)
        assertNull(accounts[2].credit)
    }
}
