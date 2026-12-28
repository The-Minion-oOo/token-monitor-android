package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * The expandable detail row and its label/value lines, shared by every list.
 */
@Composable
internal fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.padding(start = rowIndent())) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
        Text(
            value,
            color = Ink.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DesktopDetailRow(
    label: String,
    subtitle: String,
    value: String,
    detail: String,
    color: Color,
    upstreamName: String? = null,
    /** Off inside something that is already a card. */
    card: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth().then(if (card) Modifier.layerCard().cardInset() else Modifier).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (upstreamName == null) StatusDot(color, size = 10.dp)
            else UpstreamToolMark(upstreamName, color, size = 12.dp, tile = true)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(label, color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(value, color = Ink, style = MaterialTheme.typography.bodySmall)
                if (detail.isNotBlank()) Text(detail, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        RowDivider()
    }
}
