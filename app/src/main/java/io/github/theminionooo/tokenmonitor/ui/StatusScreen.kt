package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.ServiceHealth
import io.github.theminionooo.tokenmonitor.domain.ServiceProviderStatus

/*
 * Provider service status rows.
 */
internal fun LazyListScope.statusItems(
    @Suppress("UNUSED_PARAMETER") snapshot: HubSnapshot,
    @Suppress("UNUSED_PARAMETER") state: HubRepositoryState,
    serviceStatus: ServiceStatusState,
    hiddenServices: Set<String> = emptySet(),
    onCheckNow: () -> Unit = {},
    onOpenServicePage: (String) -> Unit,
) {
    val providers = serviceStatus.snapshot?.providers
    if (serviceStatus.loading && providers == null) {
        item { MutedCopy(appText(R.string.ui_checking_service_status, "Checking service status…"), modifier = Modifier.padding(vertical = 8.dp)) }
    } else if (serviceStatus.failed || providers == null) {
        // Never a blank screen: say what happened and offer the check.
        item {
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MutedCopy(if (serviceStatus.failed) appText(R.string.ui_service_status_is_unavailable_right_now_06e2d, "Service status is unavailable right now.")
                    else appText(R.string.ui_polish_status_not_checked, "Service status hasn't been checked yet."))
                OutlinedButton(onClick = onCheckNow) { Text(appText(R.string.ui_polish_check_now, "Check now")) }
            }
        }
    }
    providers?.let { list ->
        // Problems first, so an outage never hides at the bottom of the list.
        val ordered = list.filter { it.id !in hiddenServices }.sortedBy { when (it.health) { ServiceHealth.Outage -> 0; ServiceHealth.Degraded -> 1; else -> 2 } }
        item(key = "status-summary") { ServiceStatusSummary(list, serviceStatus.snapshot.checkedAt) }
        items(ordered, key = { it.id }) { provider ->
            ServiceStatusRow(provider, onOpenServicePage, summaryCheckedAt = serviceStatus.snapshot.checkedAt)
        }
    }
}

/** The counts of the services shown. A tap opens the list of all of them. */
@Composable
internal fun ServiceStatusSummary(services: List<ServiceProviderStatus>, checkedAt: Long) {
    val hidden = LocalDisplayOptions.current.hiddenServices
    val providers = services.filter { it.id !in hidden }
    var choosing by rememberSaveable { mutableStateOf(false) }
    if (choosing) ServiceChoiceSheet(services) { choosing = false }
    val counts = listOf(
        ServiceHealth.Outage to Danger, ServiceHealth.Degraded to Yellow, ServiceHealth.Ok to Success, ServiceHealth.Unknown to Muted,
    ).mapNotNull { (health, tone) -> providers.count { it.health == health }.takeIf { it > 0 }?.let { Triple(health, tone, it) } }
    val flat = LocalPalette.current.depth == null
    Surface(color = if (flat) Overlay else Color.Transparent, shape = RoundedCornerShape(10.dp), border = if (flat) BorderStroke(1.dp, Line) else null, modifier = Modifier.fillMaxWidth().then(if (flat) Modifier.padding(bottom = 12.dp) else Modifier.layerCard())) {
        Column(Modifier.clickable(role = Role.Button) { choosing = true }.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (checkedAt > 0) appText(R.string.ui_updated_1_s_62d23, "Updated %1\$s", formatRelativeAge(checkedAt, LocalNow.current)) else "", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(appText(R.string.status_choose, "Choose services"), color = Accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                counts.forEach { (health, tone, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(tone, size = 6.dp)
                        Spacer(Modifier.width(5.dp))
                        Text("${healthLabel(health)} $count", color = Ink, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                val left = services.size - providers.size
                if (left > 0) Text(appText(R.string.status_hidden, "%1\$s hidden", left), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ServiceChoiceSheet(services: List<ServiceProviderStatus>, onDismiss: () -> Unit) {
    val options = LocalDisplayOptions.current
    val change = LocalDisplayChange.current
    AppSheet(appText(R.string.status_choose, "Choose services"), onDismiss, actions = { close ->
        SheetActions {
            SheetButton(appText(R.string.trend_show_all, "Show all"), { change(options.copy(hiddenServices = emptySet())) }, SheetButtonKind.Plain, enabled = options.hiddenServices.isNotEmpty())
            SheetButton(appText(R.string.sheet_done, "Done"), close)
        }
    }) {
        Column {
            services.forEach { service ->
                val shown = service.id !in options.hiddenServices
                Row(
                    Modifier.fillMaxWidth().toggleable(shown, role = Role.Switch) { on -> change(options.copy(hiddenServices = if (on) options.hiddenServices - service.id else options.hiddenServices + service.id)) }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UpstreamToolMark(service.id, if (shown) accentFor(service.id) else Muted, size = 14.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(localizedStatusLabel(service.label), color = if (shown) Ink else Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(shown, onCheckedChange = null)
                }
            }
        }
    }
}

@Composable
private fun healthLabel(health: ServiceHealth): String = when (health) {
    ServiceHealth.Ok -> appText(R.string.ui_operational_8459f, "Operational")
    ServiceHealth.Degraded -> appText(R.string.ui_degraded_13c27, "Degraded")
    ServiceHealth.Outage -> appText(R.string.ui_outage_c708d, "Outage")
    ServiceHealth.Unknown -> appText(R.string.ui_unknown_bc781, "Unknown")
}

@Composable
internal fun ServiceStatusRow(provider: ServiceProviderStatus, onOpenServicePage: (String) -> Unit, summaryCheckedAt: Long = 0L) {
    val tone = when (provider.health) {
        ServiceHealth.Ok -> Success
        ServiceHealth.Degraded -> Yellow
        ServiceHealth.Outage -> Danger
        ServiceHealth.Unknown -> Muted
    }
    val textTone = when (provider.health) {
        ServiceHealth.Degraded -> YellowText
        ServiceHealth.Outage -> DangerText
        else -> tone
    }
    val label = healthLabel(provider.health)
    val details = buildList {
        if (provider.affectedComponents > 0) add(appText(R.string.ui_1_s_affected_6f6d4, "%1\$s affected", provider.affectedComponents))
        if (provider.incidentCount > 0) add(appText(R.string.ui_1_s_incident_2_s_074aa, "Incidents: %1\$s", provider.incidentCount, if (provider.incidentCount == 1) "" else "s"))
        if (provider.maintenanceCount > 0) add(appText(R.string.ui_1_s_maintenance_2c3be, "%1\$s maintenance", provider.maintenanceCount))
        if (isEmpty() && provider.health == ServiceHealth.Ok) add(appText(R.string.ui_no_ongoing_issues_d7bd9, "No ongoing issues"))
        // The summary already says when the list was updated; a row names its own time only when it differs.
        val now = LocalNow.current
        val age = formatRelativeAge(provider.checkedAt, now)
        if (summaryCheckedAt <= 0 || age != formatRelativeAge(summaryCheckedAt, now)) add(age)
    }.joinToString(" · ")
    Column(
        modifier = Modifier.fillMaxWidth().layerCard().clickable { onOpenServicePage(provider.pageUrl) }.then(if (LocalPalette.current.depth == null) Modifier.padding(bottom = 11.dp) else Modifier.cardInset()),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UpstreamToolMark(provider.id, if (LocalPalette.current.depth != null && provider.health == ServiceHealth.Ok) accentFor(provider.id) else tone, size = 14.dp, tile = true)
            Spacer(Modifier.width(7.dp))
            Text(localizedStatusLabel(provider.label), color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Surface(color = Color.Transparent, border = BorderStroke(1.dp, tone.copy(alpha = 0.4f)), shape = MaterialTheme.shapes.small) {
                Text(label, color = textTone, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }
        Text(localizedStatusDescription(provider.description), color = Ink.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(details, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        RowDivider()
    }
}

/** Standard Statuspage phrases and the app's own status texts in the app language; incident titles and other text pass through. */
internal fun localizedStatusDescription(text: String): String {
    val (id, english) = when (text.trim().lowercase(java.util.Locale.US)) {
        "all systems operational" -> R.string.ui_r2_status_all_operational to "All Systems Operational"
        "degraded performance" -> R.string.ui_r2_status_degraded_performance to "Degraded Performance"
        "partial service outage" -> R.string.ui_r2_status_partial_service_outage to "Partial Service Outage"
        "partial system outage" -> R.string.ui_r2_status_partial_system_outage to "Partial System Outage"
        "partially degraded service" -> R.string.ui_r2_status_partially_degraded_service to "Partially Degraded Service"
        "major outage" -> R.string.ui_r2_status_major_outage to "Major Outage"
        "under maintenance" -> R.string.ui_r2_status_under_maintenance to "Under Maintenance"
        "unknown" -> R.string.ui_unknown_bc781 to "Unknown"
        "upstream provider issues" -> R.string.ui_r2_status_upstream_issues to "Upstream provider issues"
        "unable to check status" -> R.string.ui_r2_status_unable_to_check to "Unable to check status"
        else -> return text
    }
    val translated = appText(id, english)
    return if (translated == english) text else translated
}

/** Status page names the app defines itself; brand names stay, the region words are translated. */
internal fun localizedStatusLabel(label: String): String = when (label) {
    "MiniMax (China)" -> appText(R.string.ui_r2_status_minimax_china, "MiniMax (China)")
    "MiniMax (International)" -> appText(R.string.ui_r2_status_minimax_international, "MiniMax (International)")
    else -> label
}
