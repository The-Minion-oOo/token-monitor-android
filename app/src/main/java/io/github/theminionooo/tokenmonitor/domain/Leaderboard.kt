package io.github.theminionooo.tokenmonitor.domain

import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/*
 * The desktop's public community ranking, as its service publishes it. Everything here is other people's
 * public data: names are cleaned, lists are capped and a row the app can't trust is left out.
 */
internal enum class LeaderboardPeriod(val id: String) {
    Day("day"), Week("week"), Month("month"), All("all");

    /** The service keeps daily ranks for these two only. */
    val hasTrend: Boolean get() = this == Month || this == All
}
internal enum class LeaderboardSort(val id: String) { Tokens("tokens"), Cost("cost") }

internal data class LeaderboardPerson(val id: Long, val login: String, val name: String)
internal data class LeaderboardShare(val name: String, val tokens: Long)
internal data class LeaderboardRow(
    val person: LeaderboardPerson,
    val rank: Int,
    val tokens: Long,
    val costUsd: Double,
    val tools: List<LeaderboardShare> = emptyList(),
) {
    fun value(sort: LeaderboardSort): Double = if (sort == LeaderboardSort.Tokens) tokens.toDouble() else costUsd
}

/** Pages of one ranking can only be joined while [version] stays the same. */
internal data class LeaderboardPage(
    val builtAt: Long, val version: Long, val people: Int, val rows: List<LeaderboardRow>,
    /** The places around the asked person, empty when unranked. Null when the service didn't answer that part. */
    val around: List<LeaderboardRow>? = null,
    /** How many places the service answered with, when it was asked for more than one page. */
    val limit: Int = 0,
)

/** How one UTC day ended for a person. The amounts are missing for days before the service recorded them. */
internal data class ReplayDay(val day: LocalDate, val rank: Int, val tokens: Long?, val costUsd: Double?)
internal data class ReplayTrack(val person: LeaderboardPerson, val days: List<ReplayDay>)

internal data class LeaderboardStanding(val rank: Int, val tokens: Long, val costUsd: Double, val people: Int)
internal data class LeaderboardProfile(
    val person: LeaderboardPerson,
    val standings: Map<LeaderboardSort, Map<LeaderboardPeriod, LeaderboardStanding>>,
    val tools: Map<LeaderboardPeriod, List<LeaderboardShare>>,
    /** Daily rank, oldest first. The service keeps it for the month and all-time rankings only. */
    val trend: Map<LeaderboardSort, Map<LeaderboardPeriod, List<Int>>>,
    val activeDays: Int,
    val currentStreak: Int,
    val days: Map<LocalDate, Long>,
    val today: LocalDate?,
)

internal object LeaderboardParser {
    private const val MAX_ROWS = 200
    private const val MAX_REPLAY_DAYS = 31
    private val loginPattern = Regex("[A-Za-z\\d][A-Za-z\\d_-]{0,49}")
    // Control characters and direction overrides could make one person's row imitate or garble another's.
    private val unsafe = Regex("[\\p{Cc}\\p{Cf}\\p{Co}\\p{Cn}\\u2028\\u2029]")

    fun page(raw: String): LeaderboardPage {
        val root = Json.parseToJsonElement(raw).jsonObject
        return LeaderboardPage(
            builtAt = root.long("builtAt") ?: 0,
            version = root.long("version") ?: 0,
            people = (root.long("people") ?: 0).coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
            rows = root.list("rows").take(MAX_ROWS).mapNotNull(::row).distinctBy { it.person.id },
            around = (root["around"] as? JsonObject)?.list("rows")?.take(MAX_ROWS)?.mapNotNull(::row),
            limit = (root.long("limit") ?: 0).coerceIn(0, MAX_ROWS.toLong()).toInt(),
        )
    }

    fun replay(raw: String): List<ReplayTrack> = Json.parseToJsonElement(raw).jsonObject.list("rows").take(MAX_ROWS).mapNotNull { element ->
        val value = element as? JsonObject ?: return@mapNotNull null
        val days = value.list("history").takeLast(MAX_REPLAY_DAYS).mapNotNull { entry ->
            val parts = entry as? JsonArray ?: return@mapNotNull null
            fun part(index: Int) = parts.getOrNull(index) as? JsonPrimitive
            ReplayDay(
                day = date(part(0)?.contentOrNull) ?: return@mapNotNull null,
                rank = part(1)?.longOrNull?.takeIf { it in 1..Int.MAX_VALUE }?.toInt() ?: return@mapNotNull null,
                tokens = part(2)?.longOrNull?.takeIf { it >= 0 },
                costUsd = part(3)?.doubleOrNull?.takeIf { it.isFinite() && it >= 0 },
            )
        }.distinctBy { it.day }.sortedBy { it.day }
        if (days.isEmpty()) null else ReplayTrack(person(value) ?: return@mapNotNull null, days)
    }.distinctBy { it.person.id }

    fun people(raw: String): List<LeaderboardPerson> =
        Json.parseToJsonElement(raw).jsonObject.list("rows").take(MAX_ROWS).mapNotNull(::person).distinctBy { it.id }

    fun profile(raw: String): LeaderboardProfile? {
        val root = Json.parseToJsonElement(raw).jsonObject
        val person = person(root) ?: return null
        val standings = root.child("periods")
        val mixes = root.child("mixes")
        val trend = root.child("trend")
        return LeaderboardProfile(
            person = person,
            standings = LeaderboardSort.entries.associateWith { sort ->
                byPeriod { period -> standings.child(sort.id)[period.id]?.let(::standing) }
            },
            tools = byPeriod { period -> shares((if (period == LeaderboardPeriod.All) root else mixes.child(period.id)).list("tools")).takeIf { it.isNotEmpty() } },
            trend = LeaderboardSort.entries.associateWith { sort ->
                byPeriod { period ->
                    trend.child(sort.id).list(period.id).takeLast(400).mapNotNull { ((it as? JsonArray)?.getOrNull(1) as? JsonPrimitive)?.longOrNull?.takeIf { rank -> rank in 1..Int.MAX_VALUE }?.toInt() }
                        .takeIf { it.isNotEmpty() }
                }
            },
            activeDays = (root.long("activeDays") ?: 0).coerceIn(0, 100_000).toInt(),
            currentStreak = (root.child("streak").long("current") ?: 0).coerceIn(0, 100_000).toInt(),
            days = root.list("days").takeLast(400).mapNotNull { entry ->
                val values = entry as? JsonArray ?: return@mapNotNull null
                val date = date((values.getOrNull(0) as? JsonPrimitive)?.contentOrNull) ?: return@mapNotNull null
                (values.getOrNull(1) as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 }?.let { date to it }
            }.toMap(),
            today = date(root.text("today")),
        )
    }

    private fun <T : Any> byPeriod(read: (LeaderboardPeriod) -> T?): Map<LeaderboardPeriod, T> =
        LeaderboardPeriod.entries.mapNotNull { period -> read(period)?.let { period to it } }.toMap()

    private fun row(element: JsonElement): LeaderboardRow? {
        val value = element as? JsonObject ?: return null
        val standing = standing(value) ?: return null
        return LeaderboardRow(person(value) ?: return null, standing.rank, standing.tokens, standing.costUsd, shares(value.list("tools")))
    }

    private fun person(element: JsonElement): LeaderboardPerson? {
        val value = element as? JsonObject ?: return null
        val id = value.long("id")?.takeIf { it > 0 } ?: return null
        val login = value.text("login").takeIf(loginPattern::matches) ?: return null
        val name = value.text("name").replace(unsafe, "").trim().take(60)
        return LeaderboardPerson(id, login, name.ifBlank { login })
    }

    private fun standing(element: JsonElement): LeaderboardStanding? {
        val value = element as? JsonObject ?: return null
        val rank = value.long("rank")?.takeIf { it in 1..Int.MAX_VALUE } ?: return null
        val tokens = value.long("tokens")?.takeIf { it >= 0 } ?: return null
        val cost = (value["cost"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
        return LeaderboardStanding(rank.toInt(), tokens, cost, (value.long("people") ?: 0).coerceIn(0, Int.MAX_VALUE.toLong()).toInt())
    }

    private fun shares(rows: List<JsonElement>): List<LeaderboardShare> = rows.take(100).mapNotNull { element ->
        val value = element as? JsonObject ?: return@mapNotNull null
        val name = value.text("name").replace(unsafe, "").trim().take(60).ifBlank { return@mapNotNull null }
        value.long("tokens")?.takeIf { it > 0 }?.let { LeaderboardShare(name, it) }
    }

    private fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun JsonObject.long(key: String) = (this[key] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    private fun JsonObject.list(key: String): List<JsonElement> = (this[key] as? JsonArray).orEmpty()
    private fun JsonObject.child(key: String) = this[key] as? JsonObject ?: JsonObject(emptyMap())
}
