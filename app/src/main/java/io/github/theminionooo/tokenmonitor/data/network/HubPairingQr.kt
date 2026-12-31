package io.github.theminionooo.tokenmonitor.data.network

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.github.theminionooo.tokenmonitor.data.protocol.requireStreamJsonLimits
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A validated destination awaiting review. Decoding a public address does not authorize a connection. */
internal class HubPairingQrCandidate(private val destination: HubConnection) {
    val baseUrl get() = destination.baseUrl
    val homeUrl get() = destination.fallbackUrl
    val isLocalNetwork get() = destination.allowLocalNetwork
    val requiresInternetConsent get() = destination.allowPublicHttps

    fun confirm(internetAllowed: Boolean): HubConnection? {
        if (requiresInternetConsent && !internetAllowed) return null
        return destination
    }
}

internal fun decodeHubPairingQr(raw: String): HubPairingQrCandidate? {
    if (raw.length > 4096) return null
    val payload = runCatching {
        requireStreamJsonLimits(raw)
        Json.parseToJsonElement(raw)
    }.getOrNull() as? JsonObject ?: return null
    // A desktop may add a field, such as a name. Anything that changes what the four below mean needs another version.
    if (payload.text("type") != "token-monitor-hub" || payload["version"] != JsonPrimitive(1)) return null
    val url = payload.text("url")?.takeIf { it.length in 1..512 && it.none(Char::isISOControl) } ?: return null
    val secret = payload.text("secret")?.takeIf { it.length in 1..512 && it.none { char -> char < ' ' || char == '\u007f' } }
        ?: return null
    val local = HubAddressValidator.isLocalAddress(url)
    val internet = !local && !HubAddressValidator.isTailscaleRoute(url)
    if (internet && !url.startsWith("https://", ignoreCase = true)) return null
    // Validation only determines eligibility. Confirm converts the candidate into an authorized connection.
    val allowed = HubAddressValidator.validate(url, secret, local, internet) as? HubAddressValidation.Allowed
    return allowed?.connection?.let { HubPairingQrCandidate(it.copy(fallbackUrl = payload.homeAddress(it))) }
}

/**
 * The optional home Wi-Fi address beside a Tailscale one. A code from an older desktop has none, and one
 * this phone can't use is left out, so the main address still pairs.
 */
private fun JsonObject.homeAddress(main: HubConnection): String? {
    if (!HubAddressValidator.isTailscaleRoute(main.baseUrl)) return null
    val raw = text("homeUrl")?.takeIf { it.length in 1..512 && it.none(Char::isISOControl) && HubAddressValidator.isLocalAddress(it) } ?: return null
    return (HubAddressValidator.validate(raw, main.secret, allowLocalNetwork = true) as? HubAddressValidation.Allowed)?.connection?.baseUrl
}

private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

private const val MAX_IMAGE_EDGE = 2048

/**
 * ZXing misses a few codes in every hundred, even in a perfect picture, and a picture gives only one chance.
 * A clean code is found by the strict reading, and a screenshot around one usually at half the size.
 */
internal fun readQrText(pixels: IntArray, width: Int, height: Int): String? {
    fun read(source: RGBLuminanceSource, hint: DecodeHintType) = try {
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), mapOf(hint to true)).text
    } catch (_: ReaderException) {
        null
    }
    val full = RGBLuminanceSource(width, height, pixels)
    read(full, DecodeHintType.TRY_HARDER)?.let { return it }
    read(full, DecodeHintType.PURE_BARCODE)?.let { return it }
    val halfWidth = width / 2
    val halfHeight = height / 2
    if (halfWidth == 0 || halfHeight == 0) return null
    val half = IntArray(halfWidth * halfHeight) { i ->
        val at = i / halfWidth * 2 * width + i % halfWidth * 2
        val four = intArrayOf(pixels[at], pixels[at + 1], pixels[at + width], pixels[at + width + 1])
        val gray = four.sumOf { (it shr 16 and 0xff) + (it shr 8 and 0xff) + (it and 0xff) } / 12
        gray shl 16 or (gray shl 8) or gray
    }
    return read(RGBLuminanceSource(halfWidth, halfHeight, half), DecodeHintType.TRY_HARDER)
}

/** Reads only the selected image and bounds both the bitmap and the decoder's pixel buffer. */
internal fun decodeHubPairingImage(resolver: ContentResolver, uri: Uri): HubPairingQrCandidate? {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val header = resolver.openInputStream(uri) ?: return null
        header.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val edge = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while ((edge - 1) / sample + 1 > MAX_IMAGE_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        try {
            if (bitmap.width > MAX_IMAGE_EDGE || bitmap.height > MAX_IMAGE_EDGE) return null
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            readQrText(pixels, bitmap.width, bitmap.height)?.let(::decodeHubPairingQr)
        } finally {
            bitmap.recycle()
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
