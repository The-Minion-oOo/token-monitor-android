package io.github.theminionooo.tokenmonitor.domain

import java.time.LocalDate

internal data class FixedRangePublication(val deviceId: String, val revision: String, val observedAt: String)

internal data class FixedRangeTotals(
    val key: String,
    val start: LocalDate,
    val end: LocalDate,
    val usage: UsagePeriod,
)

internal fun HubStats.fixedRangePublications(): List<FixedRangePublication> =
    devices.mapNotNull { device ->
        val revision = fixedRangeRevisions[device.id] ?: return@mapNotNull null
        if (device.id.isBlank() || device.updatedAt.isBlank()) return@mapNotNull null
        FixedRangePublication(device.id, revision, device.updatedAt)
    }
