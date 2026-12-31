package io.github.theminionooo.tokenmonitor.data.network

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.random.Random
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubPairingQrTest {
    @Test fun pairingCodeCarriesTheCanonicalAddressAndRequiredConsent() {
        val tailscale = checkNotNull(decodeHubPairingQr(code("http://100.70.10.5"))?.confirm(false))
        assertEquals("http://100.70.10.5:17321", tailscale.baseUrl)
        assertEquals("synthetic-qr-secret", tailscale.secret)
        assertFalse(tailscale.allowLocalNetwork)
        assertFalse(tailscale.allowPublicHttps)

        val local = checkNotNull(decodeHubPairingQr(code("http://10.0.2.2:17647"))?.confirm(false))
        assertTrue(local.allowLocalNetwork)
        assertFalse(local.allowPublicHttps)

        val candidate = checkNotNull(decodeHubPairingQr(code("https://hub.example.org/")))
        assertTrue(candidate.requiresInternetConsent)
        assertEquals("https://hub.example.org", candidate.baseUrl)
        assertNull(candidate.confirm(false))
        val internet = checkNotNull(candidate.confirm(true))
        assertFalse(internet.allowLocalNetwork)
        assertTrue(internet.allowPublicHttps)
    }

    @Test fun anAddedFieldDoesNotStopPairing() {
        val named = code("http://100.70.10.5").dropLast(1) + ",\"name\":\"Studio\",\"extra\":{\"a\":[1]}}"
        assertEquals("http://100.70.10.5:17321", decodeHubPairingQr(named)?.baseUrl)
        // The Rust app and the desktop write other letters as escapes, so every scanner reads the same bytes.
        assertEquals("ü😀", decodeHubPairingQr("""{"type":"token-monitor-hub","version":1,"url":"http://100.70.10.5","secret":"\u00fc\ud83d\ude00"}""")?.confirm(false)?.secret)
    }

    @Test fun aTailscaleCodeCanCarryTheHomeAddressToo() {
        val both = code("http://100.70.10.5:17324", home = "http://192.168.1.20:17324")
        val candidate = checkNotNull(decodeHubPairingQr(both))
        assertEquals("http://100.70.10.5:17324", candidate.baseUrl)
        assertEquals("http://192.168.1.20:17324", candidate.homeUrl)
        val connection = checkNotNull(candidate.confirm(false))
        assertEquals("http://192.168.1.20:17324", connection.fallbackUrl)
        assertFalse("The main address is not on the home network", connection.allowLocalNetwork)
        // Fields are read by name, wherever the desktop writes them.
        val reordered = """{"homeUrl":"http://192.168.1.20:17324","secret":"s","url":"http://100.70.10.5:17324","version":1,"type":"token-monitor-hub"}"""
        assertEquals("http://192.168.1.20:17324", decodeHubPairingQr(reordered)?.homeUrl)
    }

    /** The exact text the Rust app writes, with made-up values. */
    @Test fun theCodeOfTheRustAppIsRead() {
        val text = """{"type":"token-monitor-hub","version":1,"url":"http://100.101.102.103:17324","homeUrl":"http://192.168.1.20:17324","secret":"made-up-secret"}"""
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 320, 320, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
        val pixels = IntArray(320 * 320) { if (matrix[it % 320, it / 320]) 0xff000000.toInt() else -1 }
        val candidate = checkNotNull(decodeHubPairingQr(checkNotNull(readQrText(pixels, 320, 320))))
        assertEquals("http://100.101.102.103:17324", candidate.baseUrl)
        assertEquals("http://192.168.1.20:17324", candidate.homeUrl)
        assertEquals("made-up-secret", candidate.confirm(false)?.secret)
    }

    @Test fun anUnusableHomeAddressLeavesTheMainOneWorking() {
        val main = "http://100.70.10.5:17324"
        assertNull(decodeHubPairingQr(code(main))?.homeUrl)
        listOf("", "http://100.70.10.6:17324", "http://203.0.113.8:17324", "https://hub.example.org", "http://127.0.0.1:17324",
            "http://192.168.1.20:17324/api", "http://user@192.168.1.20", "http://192.168.1.20?secret=x", "ftp://192.168.1.20",
            "http://192.168.1.20:17324\n", "http://192.168.1.20:99999", "not an address").forEach { home ->
            val candidate = decodeHubPairingQr(code(main, home = home))
            assertEquals(home, main, candidate?.baseUrl)
            assertNull(home, candidate?.homeUrl)
        }
        val number = code(main).dropLast(1) + ",\"homeUrl\":5}"
        assertEquals(main, decodeHubPairingQr(number)?.baseUrl)
        // Only a Tailscale address needs a second one. These two keep the review and consent they have.
        assertNull(decodeHubPairingQr(code("https://hub.example.org", home = "http://192.168.1.20"))?.homeUrl)
        assertNull(decodeHubPairingQr(code("http://192.168.1.30", home = "http://192.168.1.20"))?.homeUrl)
    }

    @Test fun everyCleanPictureOfACodeIsRead() {
        val letters = ('A'..'Z') + ('a'..'z') + ('0'..'9')
        val random = Random(5)
        repeat(120) { round ->
            val secret = String(CharArray(43) { letters.random(random) })
            val text = code("http://100.70.${round}.5:17324", secret, "http://192.168.1.$round:17324".takeIf { round % 2 == 0 })
            val edge = listOf(360, 480, 720)[round % 3]
            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, edge, edge)
            val pixels = IntArray(edge * edge) { if (matrix[it % edge, it / edge]) 0xff000000.toInt() else -1 }
            assertEquals("Picture $round", text, readQrText(pixels, edge, edge))
        }
        assertNull(readQrText(IntArray(100 * 100) { -1 }, 100, 100))
        assertNull(readQrText(IntArray(1) { -1 }, 1, 1))
    }

    @Test fun scannerRejectsUnrecognizedCodesAndUnsafeDestinations() {
        val good = code("http://100.70.10.5")
        listOf(
            "https://hub.example.org",
            """{"url":"http://100.70.10.5","secret":"synthetic"}""",
            good.replace("\"version\":1", "\"version\":2"),
            good.replace("\"version\":1", "\"version\":\"1\""),
            code("http://hub.example.org"),
            code("hub.example.org"),
            code("https://203.0.113.8"),
            code("https://[2001:db8::8]"),
            code("http://10.0.2.2/api/stats"),
            code("https://user@hub.example.org"),
            code("https://hub.example.org?secret=synthetic"),
            code("http://127.0.0.1"),
            code("http://100.70.10.5", ""),
            code("http://100.70.10.5", "synthetic\r\nheader"),
            "[".repeat(90) + good + "]".repeat(90),
            " ".repeat(4097),
        ).forEach { assertNull(decodeHubPairingQr(it)) }
    }

    private fun code(url: String, secret: String = "synthetic-qr-secret", home: String? = null) = buildJsonObject {
        put("type", "token-monitor-hub")
        put("version", 1)
        put("url", url)
        put("secret", secret)
        home?.let { put("homeUrl", it) }
    }.toString()
}
