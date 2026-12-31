package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot

@Composable
internal fun LimitAttentionPanel(snapshot: HubSnapshot) {
    val notes = limitAttention(snapshot, LocalNow.current)
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val noWindows = snapshot.stats.limits.providers.none { it.windows.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = if (LocalPalette.current.depth == null) Modifier.padding(vertical = 8.dp) else Modifier.fillMaxWidth().layerCard().cardInset()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(appText(R.string.ui_quota_at_a_glance_d7262, "QUOTA AT A GLANCE"), color = Ink, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            // The estimates disclaimer is one tap away instead of a sentence on every visit.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = appText(R.string.ui_about_quota, "About these numbers")) { aboutOpen = !aboutOpen },
            ) { Icon(Icons.Outlined.Info, contentDescription = appText(R.string.ui_about_quota, "About these numbers"), tint = if (aboutOpen) Accent else Muted, modifier = Modifier.size(16.dp)) }
        }
        if (notes.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            if (!noWindows) { StatusDot(Success, size = 6.dp); Spacer(Modifier.width(8.dp)) }
            Text(if (noWindows) appText(R.string.ui_no_quota_windows_were_reported_53886, "No quota windows were reported.") else appText(R.string.ui_all_windows_healthy, "All windows healthy"),
                color = if (noWindows) Muted else Ink, style = MaterialTheme.typography.bodySmall)
        }
        // Low windows are at least as loud as the healthy line, in the meters' own warning colours.
        notes.take(4).forEach { note ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(if (note.remaining <= 15) LocalPalette.current.danger else Orange, size = 6.dp)
                Spacer(Modifier.width(8.dp))
                Text(note.text, color = Ink, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (notes.size > 4) Text(appText(R.string.ui_1_s_more_quota_notices_see_the_accounts_below_34cc3, "%1\$s more quota notices; see the accounts below.", notes.size - 4), color = Muted, style = MaterialTheme.typography.labelSmall)
        AnimatedVisibility(aboutOpen) {
            Text(appText(R.string.ui_quota_is_provider_reported_usage_costs_are_estimates_6c8ad, "Quota is provider-reported. Usage costs are estimates; subscriptions are recorded payments."), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
