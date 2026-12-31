package io.github.theminionooo.tokenmonitor.data.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import io.github.theminionooo.tokenmonitor.BuildConfig
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPage
import io.github.theminionooo.tokenmonitor.domain.LeaderboardParser
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardProfile
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.domain.ReplayTrack
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class LeaderboardException(val status: Int) : Exception("Leaderboard returned HTTP $status")

/**
 * Reads the public ranking. It sends no Hub address, secret or usage: only which list, which public account
 * numbers and which search text the page asks for. Nothing calls it before the page was allowed.
 */
internal class LeaderboardClient(
    private val open: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
) {
    /** [limit] may ask for two pages at once; an older service answers with one and leaves the limit out. [around] adds one person's place to the same answer, which saves a request. [fresh] skips the service's cache, which can hold one page of a ranking a minute longer than the next. */
    suspend fun board(period: LeaderboardPeriod, sort: LeaderboardSort, offset: Int = 0, near: Long? = null, fresh: Boolean = false, around: Long? = null, limit: Int? = null): LeaderboardPage =
        LeaderboardParser.page(get("board?period=${period.id}&sort=${sort.id}" + (if (near != null) "&near=$near" else "&offset=$offset") + (if (around != null) "&around=$around" else "") + (if (limit != null) "&limit=$limit" else "") + if (fresh) "&refresh=1" else ""))

    /** The given accounts that are ranked, with their place in the whole ranking. */
    suspend fun people(ids: Collection<Long>, period: LeaderboardPeriod, sort: LeaderboardSort): LeaderboardPage =
        LeaderboardParser.page(get("people?ids=${ids.take(MAX_IDS).joinToString(",")}&period=${period.id}&sort=${sort.id}"))

    /** Daily global ranks of up to one page of people over the last 14 days. */
    suspend fun replay(ids: Collection<Long>, period: LeaderboardPeriod, sort: LeaderboardSort): List<ReplayTrack> =
        LeaderboardParser.replay(get("people?replay=1&ids=${ids.take(MAX_REPLAY).joinToString(",")}&period=${period.id}&sort=${sort.id}"))

    suspend fun search(query: String): List<LeaderboardPerson> =
        LeaderboardParser.people(get("search?q=${URLEncoder.encode(query.trim().take(40), "UTF-8")}"))

    suspend fun profile(id: Long): LeaderboardProfile =
        LeaderboardParser.profile(get("profiles/$id")) ?: throw LeaderboardException(404)

    private suspend fun get(path: String): String =
        fetch(open("$SERVICE/v1/$path"), "application/json", MAX_JSON).toString(Charsets.UTF_8)

    companion object {
        const val HOST = "leaderboard.javis-ai.com"
        private const val SERVICE = "https://$HOST"
        const val MAX_IDS = 200
        const val MAX_REPLAY = 50
        private const val MAX_JSON = 4 * 1024 * 1024
        private const val TIMEOUT_MS = 10_000

        /** Leaving the page closes the connection, instead of waiting for it to answer or time out. */
        internal suspend fun fetch(connection: HttpURLConnection, accept: String, limit: Int): ByteArray = coroutineScope {
            val closer = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { connection.disconnect() } }
            try {
                runInterruptible(Dispatchers.IO) { read(connection, accept, limit) }
            } finally {
                closer.cancel()
            }
        }

        private fun read(connection: HttpURLConnection, accept: String, limit: Int): ByteArray = try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // A redirect would contact an address the first-visit page never named.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("User-Agent", "Token-Monitor-Android/${BuildConfig.VERSION_NAME}")
            if (connection.responseCode != 200) throw LeaderboardException(connection.responseCode)
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(output.size() + count <= limit) { "Leaderboard response is too large" }
                    output.write(buffer, 0, count)
                }
            }
            output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}

/** Profile pictures by GitHub account number, kept in memory only. A missing picture leaves the initial in place. */
internal object LeaderboardPictures {
    private const val SIZE = 96
    private val memory = LruCache<Long, Bitmap>(150)
    private val slots = Semaphore(4)

    fun cached(id: Long): Bitmap? = memory[id]

    suspend fun load(id: Long): Bitmap? = memory[id] ?: try {
        slots.withPermit {
            memory[id] ?: run {
                val connection = URL("https://avatars.githubusercontent.com/u/$id?s=$SIZE&v=4").openConnection() as HttpURLConnection
                val bytes = LeaderboardClient.fetch(connection, "image/*", 512 * 1024)
                withContext(Dispatchers.Default) { decode(bytes) }
            }?.also { memory.put(id, it) }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        if (largest !in 1..4096) return null
        // The service may ignore the size it was asked for.
        var sample = 1
        while (largest / (sample * 2) >= SIZE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
