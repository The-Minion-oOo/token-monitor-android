package io.github.theminionooo.tokenmonitor.data.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.Key
import java.security.KeyStore
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal const val LEGACY_HUB_PROFILE = "legacy"
private val profileIdPattern = Regex("[a-f0-9]{32}")
internal fun validHubProfileId(id: String): Boolean = id == LEGACY_HUB_PROFILE || profileIdPattern.matches(id)

private val HOME_NETWORK_FINGERPRINT = Regex("[a-f0-9]{64}")

/**
 * [phoneLabel] is a random name this phone uses with this one Hub, so the desktop can tell that Wi-Fi and Tailscale
 * are the same phone. It is made here, comes from nothing on the phone, and is deleted with the saved Hub.
 */
internal data class SavedHubProfile(val id: String, val name: String, val connection: HubConnection, val phoneLabel: String? = null)
internal fun newPhoneLabel(): String = UUID.randomUUID().toString().replace("-", "")
internal data class HubProfileSummary(val id: String, val name: String, val address: String)
internal data class SavedHubProfiles(val activeId: String? = null, val entries: List<SavedHubProfile> = emptyList()) {
    val active get() = entries.firstOrNull { it.id == activeId }
    fun summaries(): List<HubProfileSummary> = entries.map { HubProfileSummary(it.id, it.name, it.connection.baseUrl) }
}

internal class UnreadableSavedHubs(cause: Exception, val canReset: Boolean) :
    IllegalStateException("Saved Hubs could not be read.", cause)

internal class SavedHubProfilesChanged : IllegalStateException("Saved Hubs changed during verification.")

private fun pairingKeyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

/**
 * Encrypts the pairing record with a non-exportable Android Keystore AES key.
 * The ciphertext in SharedPreferences is useless outside this app and device.
 */
internal class SecureConnectionStore(
    context: Context,
    private val keyAlias: String = pairingKeyAlias,
    private val readKey: (String) -> Key? = { pairingKeyStore().getKey(it, null) },
    private val deleteKey: (String) -> Unit = { pairingKeyStore().deleteEntry(it) },
) {
    private val preferences = context.getSharedPreferences("secure_connection", Context.MODE_PRIVATE)

    fun read(): HubConnection? = profiles().active?.connection

    /** Selects local cache and job preferences without opening a credential. */
    fun localActiveId(): String? = synchronized(storeLock) {
        if (preferences.contains(resetPendingKey)) return@synchronized null
        val marker = try { preferences.getString(activeIdKey, null) }
        catch (_: ClassCastException) { return@synchronized null }
        if (marker != null) return@synchronized marker.takeIf(::validHubProfileId)
        LEGACY_HUB_PROFILE.takeIf { preferences.contains(ivKey) && preferences.contains(ciphertextKey) }
    }

    fun profiles(): SavedHubProfiles = profilesOrNull() ?: SavedHubProfiles()

    fun profilesOrNull(): SavedHubProfiles? = try { checkedProfiles() } catch (_: UnreadableSavedHubs) { null }

    fun checkedProfiles(): SavedHubProfiles = synchronized(storeLock) { readProfiles() }

    /** Like [checkedProfiles], and gives Hubs saved by an older version their label. Without one the app works as before. */
    fun labeledProfiles(): SavedHubProfiles = synchronized(storeLock) {
        val current = readProfiles()
        if (current.entries.none { it.phoneLabel == null }) current
        else try { write(current) } catch (_: Exception) { current }
    }

    // Only a genuinely empty store can seed a new registry. Mutations must preserve unreadable data.
    private fun readProfiles(): SavedHubProfiles = try {
        val values = preferences.all
        if (values.containsKey(resetPendingKey)) {
            throw UnreadableSavedHubs(IOException("Saved Hubs reset is incomplete."), canReset = true)
        }
        val alias = keyAliasFrom(values)
        if (!values.containsKey(ivKey) && !values.containsKey(ciphertextKey)) {
            readRecord { check(values[activeIdKey] == null || values[activeIdKey] == "") }
            SavedHubProfiles()
        } else {
            val iv = readRecord { Base64.decode(checkNotNull(values[ivKey] as? String), base64Flags) }
            val ciphertext = readRecord { Base64.decode(checkNotNull(values[ciphertextKey] as? String), base64Flags) }
            readRecord { require(iv.size == 12 && ciphertext.size >= 16) }
            val payload = decrypt(iv, ciphertext, alias)
            readRecord { decodeProfiles(payload) }
        }
    } catch (error: UnreadableSavedHubs) {
        throw error
    } catch (error: Exception) {
        throw UnreadableSavedHubs(error, canReset = error is AEADBadTagException || error is KeyPermanentlyInvalidatedException)
    }

    private inline fun <T> readRecord(block: () -> T): T = try {
        block()
    } catch (error: IllegalArgumentException) {
        throw UnreadableSavedHubs(error, canReset = true)
    } catch (error: IllegalStateException) {
        throw UnreadableSavedHubs(error, canReset = true)
    }

    /** Returns the preserved registry if it can be read again, or null after clearing it. */
    fun resetUnreadableProfiles(clearProfileData: () -> Unit): SavedHubProfiles? = synchronized(storeLock) {
        try {
            return@synchronized readProfiles()
        } catch (error: UnreadableSavedHubs) {
            if (!error.canReset) throw error
        }
        val before = preferences.all
        if (!before.containsKey(resetPendingKey)) {
            val editor = preferences.edit()
            editor.clear()
            editor.putString(keyGenerationKey, UUID.randomUUID().toString().replace("-", ""))
            val oldGeneration = before[keyGenerationKey]
            editor.putString(resetPendingKey, if (oldGeneration == null) "" else oldGeneration as? String ?: "unknown")
            if (!editor.commit()) {
                restorePreferences(before)
                throw IOException("Saved Hubs could not be reset.")
            }
        }
        // The committed marker blocks pairing until local cleanup finishes, including after a restart.
        val oldGeneration = preferences.all[resetPendingKey] as? String
        clearProfileData()
        if (oldGeneration != null && (oldGeneration.isEmpty() || profileIdPattern.matches(oldGeneration))) {
            try { deleteKey(keyAliasForGeneration(oldGeneration)) } catch (_: Exception) {
                // Pairing uses the new alias even if Android cannot remove the retired key.
            }
        }
        if (!preferences.edit().remove(resetPendingKey).commit()) {
            preferences.edit(commit = true) { putString(resetPendingKey, oldGeneration.orEmpty()) }
            throw IOException("Saved Hubs reset could not be completed.")
        }
        null
    }

    private fun restorePreferences(values: Map<String, *>) {
        preferences.edit(commit = true) {
            clear()
            for ((name, value) in values) when (value) {
                is String -> putString(name, value)
                is Boolean -> putBoolean(name, value)
                is Int -> putInt(name, value)
                is Long -> putLong(name, value)
                is Float -> putFloat(name, value)
                is Set<*> -> putStringSet(name, value.filterIsInstance<String>().toSet())
            }
        }
    }

    fun save(
        connection: HubConnection,
        resetAliases: Boolean = true,
        addedName: String? = null,
        newCacheIdentity: Boolean = false,
        expectedProfiles: SavedHubProfiles? = null,
        phoneLabel: String? = null,
    ): SavedHubProfiles = synchronized(storeLock) {
        val current = readProfiles()
        // A temporary read failure can make an existing registry look unpaired.
        if (expectedProfiles != null && current != expectedProfiles) {
            throw SavedHubProfilesChanged()
        }

        val previous = current.active
        val id = when {
            addedName != null || newCacheIdentity || (previous == null && current.entries.isNotEmpty()) ->
                UUID.randomUUID().toString().replace("-", "")
            else -> previous?.id ?: LEGACY_HUB_PROFILE
        }
        val saved = SavedHubProfile(id, cleanName(addedName ?: previous?.name.orEmpty()), connection,
            previous?.phoneLabel?.takeIf { previous.id == id } ?: phoneLabel)
        val replaced = previous?.takeIf { addedName == null }
        val entries = if (replaced == null) current.entries + saved else current.entries.map { if (it.id == replaced.id) saved else it }
        write(SavedHubProfiles(id, entries), replaced?.id?.takeIf { resetAliases || it != id })
    }

    fun updateVerifiedProfile(id: String, connection: HubConnection, expectedProfiles: SavedHubProfiles): SavedHubProfiles = synchronized(storeLock) {
        val current = readProfiles()
        if (current != expectedProfiles) throw SavedHubProfilesChanged()
        val previous = current.entries.firstOrNull { it.id == id }
            ?: throw IOException("Hub profile is no longer available.")
        val updated = current.entries.map { if (it.id == id) it.copy(connection = connection) else it }
        write(SavedHubProfiles(id, updated), id.takeIf { previous.connection.secret != connection.secret })
    }

    fun activate(id: String): SavedHubProfiles? = synchronized(storeLock) {
        val current = readProfiles()
        if (current.entries.none { it.id == id }) return@synchronized null
        if (id == current.activeId) current else write(current.copy(activeId = id))
    }

    fun rename(id: String, name: String): SavedHubProfiles = synchronized(storeLock) {
        val current = readProfiles()
        write(current.copy(entries = current.entries.map { if (it.id == id) it.copy(name = cleanName(name)) else it }))
    }

    fun remove(id: String): SavedHubProfiles = synchronized(storeLock) {
        val current = readProfiles()
        write(SavedHubProfiles(current.activeId?.takeUnless { it == id }, current.entries.filterNot { it.id == id }), id)
    }

    fun clear() = synchronized(storeLock) { preferences.edit(commit = true) { clear() } }

    /** Display data is namespaced alongside the profile that supplied it. */
    fun readModelAliases(id: String? = profiles().activeId): String? = id?.let { preferences.getString(aliasKey(it), null) }

    fun saveModelAliases(raw: String?) = synchronized(storeLock) {
        val id = profiles().activeId ?: return@synchronized
        preferences.edit { putString(aliasKey(id), raw) }
    }

    private fun cleanName(name: String): String = name.filterNot { it.isISOControl() }.trim()

    private fun aliasKey(id: String): String = if (id == LEGACY_HUB_PROFILE) "model_aliases" else "model_aliases_$id"

    private fun write(changed: SavedHubProfiles, clearAliasesFor: String? = null): SavedHubProfiles {
        val profiles = changed.copy(entries = changed.entries.map { if (it.phoneLabel == null) it.copy(phoneLabel = newPhoneLabel()) else it })
        val payload = buildJsonObject {
            put("activeId", profiles.activeId)
            put("entries", buildJsonArray {
                for (profile in profiles.entries) add(buildJsonObject {
                    put("id", profile.id)
                    put("name", profile.name)
                    put("pairing", encode(profile.connection))
                    put("phone", profile.phoneLabel)
                    if (profile.connection.approvedHomeNetworks.isNotEmpty()) {
                        put("homeNetworks", buildJsonObject {
                            profile.connection.approvedHomeNetworks.forEach { (url, fingerprint) -> put(url, fingerprint) }
                        })
                    }
                })
            })
        }
        val encrypted = encrypt(profilePrefix + payload.toString())
        val before = preferences.all
        val alias = clearAliasesFor?.let(::aliasKey)
        val editor = preferences.edit()
            .putString(ivKey, encrypted.iv)
            .putString(ciphertextKey, encrypted.ciphertext)
            .putString(activeIdKey, profiles.activeId.orEmpty())
        alias?.let(editor::remove)
        if (!editor.commit()) {
            // SharedPreferences applies a failed disk commit in memory. Restore the previous view.
            preferences.edit(commit = true) {
                putString(ivKey, before[ivKey] as? String)
                putString(ciphertextKey, before[ciphertextKey] as? String)
                putString(activeIdKey, before[activeIdKey] as? String)
                alias?.let { putString(it, before[it] as? String) }
            }
            throw IOException("Hub profile could not be saved.")
        }
        return profiles
    }

    private fun decodeProfiles(value: String): SavedHubProfiles {
        if (!value.startsWith(profilePrefix)) {
            val legacy = checkNotNull(decode(value))
            return SavedHubProfiles(LEGACY_HUB_PROFILE, listOf(SavedHubProfile(LEGACY_HUB_PROFILE, "", legacy)))
        }
        val payload = checkNotNull(Json.parseToJsonElement(value.removePrefix(profilePrefix)) as? JsonObject)
        val entries = checkNotNull(payload["entries"] as? JsonArray).map { element ->
            val entry = checkNotNull(element as? JsonObject)
            val id = checkNotNull(entry.string("id")?.takeIf(::validHubProfileId))
            val pairing = checkNotNull(entry.string("pairing")?.let(::decode))
            val homeNetworks = entry["homeNetworks"] as? JsonObject
            val approvals = listOfNotNull(pairing.baseUrl, pairing.fallbackUrl).mapNotNull { url ->
                homeNetworks?.string(url)?.takeIf { it.matches(HOME_NETWORK_FINGERPRINT) }?.let { url to it }
            }.toMap()
            SavedHubProfile(id, cleanName(entry.string("name").orEmpty()), pairing.copy(approvedHomeNetworks = approvals),
                entry.string("phone")?.takeIf(profileIdPattern::matches))
        }
        check(entries.map { it.id }.toSet().size == entries.size)
        val activeId = payload.string("activeId")
        check(activeId == null || entries.any { it.id == activeId })
        return SavedHubProfiles(activeId, entries)
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun encrypt(value: String): EncryptedValue {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, key(keyAliasFrom(preferences.all), create = true))
        return EncryptedValue(
            iv = Base64.encodeToString(cipher.iv, base64Flags),
            ciphertext = Base64.encodeToString(
                cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8)),
                base64Flags,
            ),
        )
    }

    private fun decrypt(iv: ByteArray, ciphertext: ByteArray, alias: String): String {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(alias, create = false),
            GCMParameterSpec(128, iv),
        )
        return cipher.doFinal(ciphertext).toString(StandardCharsets.UTF_8)
    }

    private fun keyAliasForGeneration(generation: String): String {
        if (generation.isEmpty()) return keyAlias
        require(profileIdPattern.matches(generation))
        return "${keyAlias}_$generation"
    }

    private fun keyAliasFrom(values: Map<String, *>): String = readRecord {
        val generation = values[keyGenerationKey]
        keyAliasForGeneration(if (generation == null) "" else checkNotNull(generation as? String))
    }

    private fun key(alias: String, create: Boolean): SecretKey {
        (readKey(alias) as? SecretKey)?.let { return it }
        if (!create) throw UnreadableSavedHubs(IllegalStateException("Saved Hubs key is missing."), canReset = true)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keyStoreName).apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    // Layout: url.secret.allowLocal.fallbackUrl.allowPublicHttps. Empty fallback
    // keeps the consent field in a fixed position. Old 3/4-field records stay off.
    internal fun encode(connection: HubConnection): String = listOf(
        encodePart(connection.baseUrl),
        encodePart(connection.secret),
        connection.allowLocalNetwork.toString(),
        encodePart(connection.fallbackUrl.orEmpty()),
        connection.allowPublicHttps.toString(),
    ).joinToString(".")

    internal fun decode(value: String): HubConnection? {
        val parts = value.split('.', limit = 6)
        if (parts.size !in 3..5) return null
        val url = decodePart(parts[0]) ?: return null
        val secret = decodePart(parts[1]) ?: return null
        val allowLocalNetwork = parts[2].toBooleanStrictOrNull() ?: return null
        val fallbackUrl = parts.getOrNull(3)?.let { decodePart(it) ?: return null }?.takeIf { it.isNotBlank() }
        val allowPublicHttps = parts.getOrNull(4)?.let { it.toBooleanStrictOrNull() ?: return null } ?: false
        return HubConnection(url, secret, allowLocalNetwork, fallbackUrl, allowPublicHttps)
    }

    private fun encodePart(value: String): String = Base64.encodeToString(
        value.toByteArray(StandardCharsets.UTF_8),
        base64Flags,
    )

    private fun decodePart(value: String): String? = runCatching {
        Base64.decode(value, base64Flags).toString(StandardCharsets.UTF_8)
    }.getOrNull()

    private data class EncryptedValue(val iv: String, val ciphertext: String)

    private companion object {
        val storeLock = Any()
        const val profilePrefix = "profiles-v1:"
        const val activeIdKey = "active_profile_id"
        const val keyStoreName = "AndroidKeyStore"
        const val pairingKeyAlias = "token_monitor_hub_connection_v1"
        const val transformation = "AES/GCM/NoPadding"
        const val ivKey = "iv"
        const val ciphertextKey = "ciphertext"
        const val keyGenerationKey = "pairing_key_generation"
        const val resetPendingKey = "pairing_reset_pending"
        const val base64Flags = Base64.NO_WRAP or Base64.URL_SAFE
    }
}
