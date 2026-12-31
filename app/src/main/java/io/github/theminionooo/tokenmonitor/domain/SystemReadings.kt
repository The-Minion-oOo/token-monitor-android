package io.github.theminionooo.tokenmonitor.domain

/** One computer's totals at [at], on the phone's clock. A measurement the computer couldn't take is null. */
internal data class SystemReading(
    val deviceId: String,
    val at: Long,
    /** Percent of all processors, and of the busiest graphics card. */
    val cpu: Double? = null,
    val gpu: Double? = null,
    /** Bytes in use and in total. */
    val ram: Double,
    val total: Double,
    /** Bytes per second: network down and up, disk read and written. */
    val rx: Double? = null,
    val tx: Double? = null,
    val read: Double? = null,
    val write: Double? = null,
    /** All drives together, from desktop v0.118.0 on. */
    val storage: StorageReading? = null,
) {
    val ramShare: Double get() = ram / total * 100
}

/** Bytes. */
internal data class StorageReading(val total: Double, val free: Double) {
    val used: Double get() = total - free
    val usedShare: Double get() = used / total * 100
}

/** What the Hub answered when it was asked how its computers are doing. */
internal sealed interface SystemAnswer {
    data class Readings(val rows: List<SystemReading>) : SystemAnswer
    /** The Hub is older than desktop v0.117.0. */
    data object Unsupported : SystemAnswer
    /** The Hub shares readings only when it has a secret. */
    data object NeedsSecret : SystemAnswer
    data object Unreachable : SystemAnswer
}

/** Keeps up to [KEEP_MS] of readings per computer. The Hub stores only the latest, so a chart starts when the page opens. */
internal data class SystemHistory(val byDevice: Map<String, List<SystemReading>> = emptyMap()) {
    fun latest(deviceId: String): SystemReading? = byDevice[deviceId]?.lastOrNull()

    /** Asking again before a computer reported again brings the same reading, a little older. */
    fun plus(rows: List<SystemReading>): SystemHistory = SystemHistory(byDevice + rows.associate { row ->
        val known = byDevice[row.deviceId].orEmpty()
        val last = known.lastOrNull()
        row.deviceId to when {
            last == null -> listOf(row)
            // The phone's clock was set back, so the old times mean nothing now.
            row.at < last.at - SAME_MS -> listOf(row)
            row.at <= last.at || row.at - last.at < SAME_MS && row.copy(at = last.at) == last -> known
            else -> (known + row).dropWhile { row.at - it.at > KEEP_MS }
        }
    })

    companion object {
        const val KEEP_MS = 15 * 60_000L
        /** The two clocks and the network make one reading's age wobble by about this much. */
        const val SAME_MS = 4_000L
        /** Computers report every 10 seconds while someone looks and every 30 otherwise. A longer pause is a gap, not a line. */
        const val GAP_MS = 45_000L
    }
}
