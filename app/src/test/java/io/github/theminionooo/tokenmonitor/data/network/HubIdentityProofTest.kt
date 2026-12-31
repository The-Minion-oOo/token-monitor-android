package io.github.theminionooo.tokenmonitor.data.network

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubIdentityProofTest {
    /** The desktop has the same example, so both sides keep agreeing. */
    @Test fun `the shared example gives the shared proof`() {
        assertEquals("jED9tYfpwN5DzUTYcmZ7yrmp367b6TyfYljSPO_Sy5o", HubIdentityProof.proof(SECRET, "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8", "192.168.1.23:17321"))
    }

    @Test fun `only the right secret, question and address match`() {
        val challenge = HubIdentityProof.challenge()
        val answer = HubIdentityProof.proof(SECRET, challenge, "192.168.1.23:17321")
        assertEquals(43, challenge.length)
        assertNotEquals(challenge, HubIdentityProof.challenge())
        assertTrue(HubIdentityProof.matches(answer, SECRET, challenge, "http://192.168.1.23:17321"))
        assertFalse(HubIdentityProof.matches(answer, "another-secret", challenge, "http://192.168.1.23:17321"))
        assertFalse(HubIdentityProof.matches(answer, SECRET, HubIdentityProof.challenge(), "http://192.168.1.23:17321"))
        assertFalse("An answer passed on from the real Hub", HubIdentityProof.matches(answer, SECRET, challenge, "http://192.168.1.66:17321"))
        assertFalse(HubIdentityProof.matches(answer, SECRET, challenge, "http://192.168.1.23:18000"))
        assertFalse(HubIdentityProof.matches(null, SECRET, challenge, "http://192.168.1.23:17321"))
        assertFalse(HubIdentityProof.matches("", SECRET, challenge, "http://192.168.1.23:17321"))
    }

    @Test fun `a Hub without the proof is only a Hub that has to be asked about`() {
        val health = """{"ok":true,"role":"hub"}"""
        assertFalse(knows { 200 to health })
        assertFalse(knows { 401 to """{"error":"unauthorized"}""" })
        assertFalse(knows { 200 to """{"ok":true,"role":"hub","identity":null}""" })
        assertFalse(knows { 200 to """{"ok":true,"role":"hub","identity":"yes"}""" })
        assertFalse(knows { 200 to """{"ok":true,"role":"hub","identity":{"proof":7}}""" })
        assertFalse(knows { 200 to "<html>router</html>" })
        assertTrue(knows { (challenge, address) -> 200 to """{"ok":true,"role":"hub","identity":{"version":1,"proof":"${HubIdentityProof.proof(SECRET, challenge, address)}"}}""" })
    }

    private fun knows(answer: (Pair<String, String>) -> Pair<Int, String>): Boolean {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var authorization: String? = null
        server.createContext("/api/health") { exchange ->
            authorization = exchange.requestHeaders.getFirst("Authorization")
            val (status, body) = answer(exchange.requestURI.query.removePrefix("challenge=") to "127.0.0.1:${server.address.port}")
            exchange.sendResponseHeaders(status, body.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(body.toByteArray()) }
        }
        server.start()
        return try {
            HubApiClient().use { it.hubKnowsSecret("http://127.0.0.1:${server.address.port}", SECRET, 1_500) }
                .also { assertNull("The secret must not be sent", authorization) }
        } finally { server.stop(0) }
    }

    private companion object { const val SECRET = "synthetic-hub-secret-for-tests-0001" }
}
