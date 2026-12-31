package io.github.theminionooo.tokenmonitor.data.network

import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Lets a Hub show that it knows the pairing secret before the phone sends it anything secret.
 *
 * The phone adds a random challenge to the public health request. A Hub that supports this answers with an HMAC of
 * that challenge and of the address the request reached it on, keyed with the secret. A Hub that doesn't know the
 * question ignores it, and then a person decides. The address is part of the proof, so another computer can't pass
 * the question on to the real Hub and present its answer as its own.
 */
internal object HubIdentityProof {
    private const val label = "token-monitor-hub-identity-v1"
    private val random = SecureRandom()

    fun challenge(): String = encode(ByteArray(32).also(random::nextBytes))

    fun proof(secret: String, challenge: String, address: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret.toByteArray(), "HmacSHA256")) }
        return encode(mac.doFinal("$label\n$challenge\n$address".toByteArray()))
    }

    /** True only for the answer of a Hub that knows [secret] and was reached at [baseUrl] itself. */
    fun matches(answer: String?, secret: String, challenge: String, baseUrl: String): Boolean {
        val address = runCatching { URI(baseUrl) }.getOrNull()?.takeIf { it.host != null && it.port > 0 } ?: return false
        if (answer == null || secret.isEmpty()) return false
        return MessageDigest.isEqual(answer.toByteArray(), proof(secret, challenge, "${address.host}:${address.port}").toByteArray())
    }

    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
