package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import java.text.NumberFormat

@Composable
internal fun SessionToolSubtotal(usage: UsagePeriod, tool: String, fromHistory: Boolean) {
    // The displayed list can be filtered or incomplete. The period maps carry the tool totals.
    val tokens = usage.clients[tool]?.takeIf { it >= 0 }
    val cost = usage.toolSpending(tool, fromHistory).costUsd
    val unpriced = usage.clientUnpricedTokens[tool] ?: 0
    val share = tokens?.takeIf { usage.totalTokens > 0 && it <= usage.totalTokens }
        ?.div(usage.totalTokens.toDouble())
    val shareText = share?.let {
        val percent = NumberFormat.getPercentInstance(AppLanguage.locale()).apply { maximumFractionDigits = 1 }
        val formatted = if (it > 0 && it < 0.001) "<${percent.format(0.001)}" else percent.format(it)
        appText(R.string.ui_session_subtotal_share, "%1\$s of period tokens", formatted)
    }

    Surface(
        color = Overlay,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(appText(R.string.ui_session_tool_subtotal, "%1\$s subtotal", tool.displayName()),
                color = Ink, style = MaterialTheme.typography.labelMedium)
            Text(listOfNotNull(tokens?.let(::formatTokens) ?: "—", shareText).joinToString(" · "),
                color = Ink, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (cost != null) displayUsageCost(cost, unpriced)
                else appText(R.string.ui_spending_cost_unavailable, "Cost not reported"),
                color = Muted, style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
