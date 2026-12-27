package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint

/** Says what the chart counts, and opens the list to change it. */
@Composable
internal fun TrendFilterButton(chosen: List<String>, byModel: Boolean, onOpen: () -> Unit) {
    val names = when {
        chosen.isNotEmpty() -> chosen.joinToString(", ") { if (byModel) it else it.displayName() }
        byModel -> appText(R.string.trend_all_models, "All models")
        else -> appText(R.string.trend_all_tools, "All tools")
    }
    OutlinedButton(onOpen, Modifier.fillMaxWidth()) {
        Text(appText(R.string.trend_showing, "Showing: %1\$s", names), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Each tick changes the chart at once; no tick at all means everything. */
@Composable
internal fun TrendFilterDialog(history: List<HistoryPoint>, byModel: Boolean, chosen: List<String>, onChange: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember(history, byModel) {
        history.flatMap { (if (byModel) it.perModel else it.perClient).entries }.groupBy({ it.key }, { it.value.tokens }).mapValues { it.value.sum() }
            .filterValues { it > 0 }.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
    fun label(name: String) = if (byModel) name else name.displayName()
    AppSheet(if (byModel) appText(R.string.trend_choose_models, "Choose models") else appText(R.string.trend_choose_tools, "Choose tools"), onDismiss, actions = { close ->
        SheetActions {
            SheetButton(appText(R.string.trend_show_all, "Show all"), { onChange(emptyList()) }, SheetButtonKind.Plain, enabled = chosen.isNotEmpty())
            SheetButton(appText(R.string.sheet_done, "Done"), close)
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CompactSearchField(query, { query = it }, appText(R.string.ui_find_a_tool_or_model_c5588, "Find a tool or model"))
            all.filter { label(it.first).contains(query.trim(), ignoreCase = true) }.take(60).forEach { (name, tokens) ->
                val on = name in chosen
                Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { onChange(if (on) chosen - name else chosen + name) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(on, onCheckedChange = null)
                    Spacer(Modifier.width(10.dp))
                    if (byModel) ModelMark(name, accentFor(name), size = 10.dp) else UpstreamToolMark(name, accentFor(name), size = 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(label(name), color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    Text(formatCompactTokens(tokens), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
