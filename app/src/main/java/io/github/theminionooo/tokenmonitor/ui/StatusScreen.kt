package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    onOpenServicePage: (String) -> Unit,
) {
    if (serviceStatus.loading && serviceStatus.snapshot == null) {
        item { MutedCopy(appText(R.string.ui_checking_service_status, "Checking service status…"), modifier = Modifier.padding(vertical = 8.dp)) }
    } else if (serviceStatus.failed) {
        item { MutedCopy(appText(R.string.ui_service_status_is_unavailable_right_now_06e2d, "Service status is unavailable right now."), modifier = Modifier.padding(vertical = 8.dp)) }
    }
    serviceStatus.snapshot?.providers?.let { providers ->
        items(providers, key = { it.id }) { provider ->
            ServiceStatusRow(provider, onOpenServicePage)
        }
    }
}

@Composable
internal fun ServiceStatusRow(provider: ServiceProviderStatus, onOpenServicePage: (String) -> Unit) {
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
    val label = when (provider.health) {
        ServiceHealth.Ok -> appText(R.string.ui_operational_8459f, "Operational")
        ServiceHealth.Degraded -> appText(R.string.ui_degraded_13c27, "Degraded")
        ServiceHealth.Outage -> appText(R.string.ui_outage_c708d, "Outage")
        ServiceHealth.Unknown -> appText(R.string.ui_unknown_bc781, "Unknown")
    }
    val details = buildList {
        if (provider.affectedComponents > 0) add(appText(R.string.ui_1_s_affected_6f6d4, "%1\$s affected", provider.affectedComponents))
        if (provider.incidentCount > 0) add(appText(R.string.ui_1_s_incident_2_s_074aa, "Incidents: %1\$s", provider.incidentCount, if (provider.incidentCount == 1) "" else "s"))
        if (provider.maintenanceCount > 0) add(appText(R.string.ui_1_s_maintenance_2c3be, "%1\$s maintenance", provider.maintenanceCount))
        if (isEmpty() && provider.health == ServiceHealth.Ok) add(appText(R.string.ui_no_ongoing_issues_d7bd9, "No ongoing issues"))
        add(formatRelativeAge(provider.checkedAt, LocalNow.current))
    }.joinToString(" · ")
    Column(
        modifier = Modifier.fillMaxWidth().clickable { onOpenServicePage(provider.pageUrl) }.padding(bottom = 11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UpstreamToolMark(provider.id, tone, size = 14.dp)
            Spacer(Modifier.width(7.dp))
            Text(provider.label, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Surface(color = Color.Transparent, border = BorderStroke(1.dp, tone.copy(alpha = 0.4f)), shape = MaterialTheme.shapes.small) {
                Text(label, color = textTone, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }
        Text(provider.description, color = Ink.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(details, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        HorizontalDivider(color = Line)
    }
}
