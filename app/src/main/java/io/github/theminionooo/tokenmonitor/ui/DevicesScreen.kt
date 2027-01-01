package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.ToolHealth
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import java.time.LocalDate

/*
 * Devices list with expandable per-device detail.
 */
internal fun LazyListScope.deviceItems(devices: List<DeviceUsage>, period: DashboardPeriod, date: LocalDate? = null) {
    if (devices.isEmpty()) item { MutedCopy(appText(R.string.ui_no_devices_have_checked_in_to_this_hub_e461f, "No devices have checked in to this Hub."), modifier = Modifier.padding(vertical = 12.dp)) }
    else {
        val today = date ?: LocalDate.now()
        val usages = devices.map { period.usage(it, today) }
        val maximum = usages.maxOf { it.totalTokens }.coerceAtLeast(1L)
        val keys = uniqueKeys(devices) { it.id }
        itemsIndexed(devices, key = { index, _ -> keys[index] }) { index, device ->
            val usage = LocalModelNames.current.usage(usages[index])
            val operatingSystem = listOf(device.osName.ifBlank { device.platform.displayName() }, device.osVersion)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .let { system -> listOf(system, desktopVersionLabel(device.appVersion)).filter { it.isNotBlank() }.joinToString(" · ") }
            val syncCadence = device.syncUploadIntervalMs?.takeIf { it > 0 }?.let { appText(R.string.ui_uploads_every_1_s_76b6c, "Uploads every %1\$s", formatDuration(it)) } ?: appText(R.string.ui_live_uploads_185db, "Live uploads")
            DeviceUsageRow(
                device = device,
                usage = usage,
                operatingSystem = operatingSystem,
                syncCadence = syncCadence,
                ratio = usage.totalTokens.toFloat() / maximum,
            )
        }
    }
}

/** The system with its version, then the sync time. The time moves to its own line, without the dot between them, when both do not fit in one. */
@Composable
private fun SystemAndSync(system: String, sync: String, behind: Boolean) {
    val style = MaterialTheme.typography.labelSmall
    Layout(content = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (behind) {
                StatusDot(Orange, size = 5.dp)
                Spacer(Modifier.width(4.dp))
            }
            Text(sync, color = if (behind) OrangeText else Muted, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (system.isNotBlank()) {
            Text(system, color = Muted, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (behind) Spacer(Modifier.width(6.dp)) else Text(" · ", color = Muted, style = style, maxLines = 1)
        }
    }) { parts, constraints ->
        val placed = parts.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val time = placed[0]
        val name = placed.getOrNull(1)
        val between = placed.getOrNull(2)
        val inOne = (name?.width ?: 0) + (between?.width ?: 0) + time.width
        val wraps = name != null && inOne > constraints.maxWidth
        val line = maxOf(time.height, name?.height ?: 0)
        layout(
            (if (wraps) maxOf(name.width, time.width) else inOne).coerceIn(constraints.minWidth, constraints.maxWidth),
            if (wraps) name.height + time.height else line,
        ) {
            if (wraps) {
                name.placeRelative(0, 0)
                time.placeRelative(0, name.height)
            } else {
                name?.placeRelative(0, (line - name.height) / 2)
                between?.placeRelative(name?.width ?: 0, (line - between.height) / 2)
                time.placeRelative(inOne - time.width, (line - time.height) / 2)
            }
        }
    }
}

/** Token Monitor Rust numbers its own previews, so it goes by the name of its release instead of looking like an old desktop version. */
internal fun desktopVersionLabel(version: String): String {
    if (version.isBlank()) return ""
    val preview = version.substringAfter("-preview.", "")
    return if (preview.isNotEmpty() && preview.all(Char::isDigit)) "Rust Preview $preview" else "v${version.removePrefix("v")}"
}

@Composable
internal fun DeviceUsageRow(
    device: DeviceUsage,
    usage: UsagePeriod,
    operatingSystem: String,
    syncCadence: String,
    ratio: Float,
) {
    val expandable = usage.clients.isNotEmpty() || usage.models.isNotEmpty() || device.trackedClients.isNotEmpty() || device.toolHealth.isNotEmpty()
    var expanded by rememberSaveable(device.id) { mutableStateOf(false) }
    val motionEnabled = LocalInteractionMotion.current
    val tone = if (device.stale) Muted else Blue
    Column(
        modifier = Modifier.fillMaxWidth().layerCard().then(
            if (expandable) Modifier.clickable { expanded = !expanded } else Modifier,
        ).cardInset().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceHardwareMark(deviceMarkKind(device.deviceKind, device.platform), if (device.stale) Muted else if (LocalPalette.current.depth != null) tone else Ink, size = 13.dp, tile = true)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(device.hostname.ifBlank { device.id }, color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = rowNameLines(), overflow = TextOverflow.Ellipsis)
                // A device that hasn't uploaded for over an hour gets an orange dot and orange sync time.
                val now = LocalNow.current
                val behind = !device.stale && runCatching { now - java.time.Instant.parse(device.updatedAt).toEpochMilli() > 3_600_000L }.getOrDefault(false)
                val sync = if (device.stale) appText(R.string.ui_stale_189cc, "Stale") else appText(R.string.ui_synced_1_s_66884, "Synced %1\$s", device.updatedAt.relativeAge(now)).trimEnd()
                SystemAndSync(operatingSystem, sync, behind)
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                RowTokenValue(usage.totalTokens)
                Text(displayUsageCost(usage.costUsd, usage.unpricedTokens), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        UsageBar(ratio, tone)
        val attention = device.toolHealth.values.count { it.state == ToolHealth.State.Attention }
        if (attention > 0 && !expanded) Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(Orange, size = 5.dp)
            Spacer(Modifier.width(6.dp))
            Text(if (attention == 1) appText(R.string.tool_health_one, "1 tool needs attention") else appText(R.string.tool_health_many, "%1\$s tools need attention", attention),
                color = OrangeText, style = MaterialTheme.typography.labelSmall)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (motionEnabled) 160 else 0)) + expandVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)),
            exit = fadeOut(tween(if (motionEnabled) 100 else 0)) + shrinkVertically(tween(if (motionEnabled) 180 else 0, easing = DesktopEaseOut)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val total = usage.totalTokens.coerceAtLeast(1L)
                usage.clients.entries.sortedByDescending { it.value }.forEach { (client, tokens) ->
                    Row(modifier = Modifier.padding(start = rowIndent()), verticalAlignment = Alignment.CenterVertically) {
                        UpstreamToolMark(client, accentFor(client), size = 8.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(client.displayName(), color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${formatShare(tokens.toDouble() / total)}  ${formatTokens(tokens)}", color = Ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (usage.models.isNotEmpty()) {
                    HorizontalDivider(color = Line, modifier = Modifier.padding(start = rowIndent(), top = 6.dp, bottom = 4.dp))
                    Text(appText(R.string.ui_top_models_on_this_device_fd9dc, "TOP MODELS ON THIS DEVICE"), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent()))
                }
                usage.models.entries.sortedByDescending { it.value }.take(4).forEach { (model, tokens) ->
                    Row(modifier = Modifier.padding(start = rowIndent(), top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        ModelMark(model, accentFor(model), size = 8.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(model, color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatCompactTokens(tokens), color = Ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
                ToolHealthRows(device)
                Text(
                    listOf(syncCadence, if (device.historyAvailable == true) appText(R.string.ui_history_available_f6cf4, "History available") else null).filterNotNull().joinToString(" · "),
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = rowIndent(), top = 2.dp),
                )
            }
        }
        RowDivider()
    }
}

/** Tools the desktop tracks but can't fully read, worst first. Tools it never found are only counted: most people have a few of them. */
@Composable
private fun ToolHealthRows(device: DeviceUsage) {
    val rows = device.toolHealth.entries.filter { it.value.state == ToolHealth.State.Attention || it.value.state == ToolHealth.State.Waiting }
        .sortedWith(compareBy({ it.value.state != ToolHealth.State.Attention }, { it.key.displayName() }))
    val missing = device.toolHealth.values.count { it.state == ToolHealth.State.Unavailable }
    if (rows.isEmpty() && missing == 0) return
    HorizontalDivider(color = Line, modifier = Modifier.padding(start = rowIndent(), top = 6.dp, bottom = 4.dp))
    Text(appText(R.string.tool_health_title, "TOOL HEALTH"), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent()))
    rows.forEach { (client, health) ->
        val attention = health.state == ToolHealth.State.Attention
        Row(Modifier.padding(start = rowIndent(), top = 3.dp, bottom = 3.dp)) {
            Row(Modifier.padding(top = 4.dp)) { UpstreamToolMark(client, accentFor(client), size = 8.dp) }
            Spacer(Modifier.width(7.dp))
            Column(verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(client.displayName(), color = if (attention) OrangeText else Ink, style = MaterialTheme.typography.bodySmall)
                Text(listOf(toolHealthReason(health), health.lastSuccessAt.relativeAge(LocalNow.current).takeIf { attention && it.isNotBlank() }
                    ?.let { appText(R.string.tool_health_last_success, "Last succeeded %1\$s", it) }).filterNotNull().joinToString(" "),
                    color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (missing > 0) Text(appText(R.string.tool_health_missing, "Tracked tools not found on this device: %1\$s", missing), color = Muted,
        style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent(), top = 2.dp))
}

internal fun toolHealthReason(health: ToolHealth): String = when (health.code) {
    "sync-timeout" -> appText(R.string.tool_health_timeout, "The last sync timed out, so these numbers may be old.")
    "sync-spawn-failed" -> appText(R.string.tool_health_start, "The desktop couldn't start the sync.")
    "wsl-detected-no-data" -> appText(R.string.tool_health_wsl, "Found in WSL, but it returned no usage.")
    else -> if (health.state == ToolHealth.State.Attention) appText(R.string.tool_health_failed, "The last sync failed, so these numbers may be old.")
        else appText(R.string.tool_health_no_usage, "Found, but nothing has been counted yet.")
}
