package io.github.theminionooo.tokenmonitor.data.storage

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import io.github.theminionooo.tokenmonitor.data.network.WireHubSnapshot
import io.github.theminionooo.tokenmonitor.data.protocol.HubStreamProtocol
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Non-secret last-success cache, kept as one compressed file in private storage.
 *
 * Hub JSON compresses roughly ten to one, and a file is read only when the app
 * starts, so a large history no longer has to stay resident the way a
 * SharedPreferences string would. Writes go through [AtomicFile], so a crash
 * mid-write leaves the previous snapshot intact.
 */
internal class SnapshotCache(context: Context, private val profileId: String = SecureConnectionStore(context).localActiveId() ?: LEGACY_HUB_PROFILE) {
    init { require(validHubProfileId(profileId)) }
    private val file = AtomicFile(File(context.filesDir, if (profileId == LEGACY_HUB_PROFILE) fileName else "hub-$profileId.bin"))
    private val legacyPreferences = context.getSharedPreferences(legacyPreferencesName, Context.MODE_PRIVATE)

    fun read(): WireHubSnapshot? = synchronized(ioLock) {
        runCatching { readFile() }.getOrNull() ?: if (profileId == LEGACY_HUB_PROFILE) migrateLegacy() else null
    }

    fun save(snapshot: WireHubSnapshot): Unit = synchronized(ioLock) {
        try {
            val stats = if (snapshot.freshness == null) HubStreamProtocol.normalizeComplete(snapshot.stats) else snapshot.resolvedStats
            val normalized = snapshot.copy(stats = stats, freshness = null)
            val bounded = if (normalized.approximateBytes() <= maxUncompressedBytes) normalized else normalized.copy(devices = null, history = null)
            if (bounded.approximateBytes() > maxUncompressedBytes) return
            val output = file.startWrite()
            try {
                // Close the compressor without closing the descriptor before AtomicFile syncs it.
                val sink = object : OutputStream() {
                    override fun write(value: Int) = output.write(value)
                    override fun write(bytes: ByteArray, offset: Int, length: Int) = output.write(bytes, offset, length)
                    override fun flush() = output.flush()
                }
                DataOutputStream(GZIPOutputStream(sink)).use { data ->
                    data.writeInt(formatVersion)
                    data.writeLong(bounded.capturedAt)
                    data.writePart(bounded.health)
                    data.writePart(bounded.stats)
                    data.writePart(bounded.devices)
                    data.writePart(bounded.history)
                    data.writePart(bounded.subscriptions)
                    data.flush()
                }
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        } catch (_: Exception) {
            // A later Hub update can retry; keep the previous atomic snapshot.
        }
    }

    fun clear() = synchronized(ioLock) {
        file.delete()
        if (profileId == LEGACY_HUB_PROFILE) legacyPreferences.edit { clear() }
    }

    private fun readFile(): WireHubSnapshot? {
        val input = try { file.openRead() } catch (_: FileNotFoundException) { return null }
        input.use { source ->
            return DataInputStream(GZIPInputStream(BufferedInputStream(source))).use { data ->
                if (data.readInt() != formatVersion) return null
                val capturedAt = data.readLong()
                WireHubSnapshot(
                    health = data.readPart() ?: return null,
                    stats = data.readPart() ?: return null,
                    devices = data.readPart(),
                    history = data.readPart(),
                    subscriptions = data.readPart(),
                    capturedAt = capturedAt,
                )
            }
        }
    }

    /** Reads a snapshot written by the first release's SharedPreferences store, then retires it. */
    private fun migrateLegacy(): WireHubSnapshot? {
        val encoded = legacyPreferences.getString(legacySnapshotKey, null) ?: return null
        val snapshot = runCatching {
            val parts = encoded.split('.', limit = 6)
            if (parts.size != 6) return@runCatching null
            WireHubSnapshot(
                health = decodeLegacy(parts[0]),
                stats = decodeLegacy(parts[1]),
                devices = decodeLegacy(parts[2]).ifBlank { null },
                history = decodeLegacy(parts[3]).ifBlank { null },
                subscriptions = decodeLegacy(parts[4]).ifBlank { null },
                capturedAt = parts[5].toLong(),
            )
        }.getOrNull()
        legacyPreferences.edit { clear() }
        snapshot?.let(::save)
        return snapshot
    }

    private fun decodeLegacy(value: String): String =
        android.util.Base64.decode(value, android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE).toString(StandardCharsets.UTF_8)

    private fun DataOutputStream.writePart(value: String?) {
        if (value == null) {
            writeInt(-1)
            return
        }
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readPart(): String? {
        val length = readInt()
        if (length < 0) return null
        if (length > maxUncompressedBytes) throw IllegalStateException("Cached snapshot part is too large.")
        val bytes = ByteArray(length)
        readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun WireHubSnapshot.approximateBytes(): Int =
        health.length + stats.length + (devices?.length ?: 0) + (history?.length ?: 0) + (subscriptions?.length ?: 0)

    companion object {
        fun clearSavedHubs(context: Context): Unit = synchronized(ioLock) {
            val directory = context.filesDir
            val names = directory.list() ?: throw IOException("Could not list saved readings.")
            for (name in names) {
                if (name == fileName || name == "$fileName.bak" || name == "$fileName.new" || profileFile.matches(name)) {
                    val file = directory.resolve(name)
                    if (!file.delete() && file.exists()) throw IOException("Could not remove a saved reading.")
                }
            }
            val preferences = context.getSharedPreferences(legacyPreferencesName, Context.MODE_PRIVATE)
            if (!preferences.edit().clear().commit()) throw IOException("Could not clear legacy readings.")
        }

        // Repository and widget use separate instances of AtomicFile in one process.
        private val ioLock = Any()
        private val profileFile = Regex("hub-([a-f0-9]{32})\\.bin(?:\\.bak|\\.new)?")
        private const val fileName = "last-snapshot.bin"
        private const val formatVersion = 2
        // Generous: a year of per-model daily history is well under this, and it gzips to a tenth.
        private const val maxUncompressedBytes = 16 * 1024 * 1024
        private const val legacyPreferencesName = "snapshot_cache"
        private const val legacySnapshotKey = "last_success_v1"
    }
}
