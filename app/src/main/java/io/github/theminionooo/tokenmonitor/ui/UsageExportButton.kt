package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.shareUsageFile
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.UsageExport
import io.github.theminionooo.tokenmonitor.domain.usageCsv
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Shares the daily history as a spreadsheet, by tool or by model. */
@Composable
internal fun UsageExportButton(history: List<HistoryPoint>) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = history.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
        Text(appText(R.string.usage_export, "Export usage"))
    }
    if (open) UsageExportDialog(history) { open = false }
}

@Composable
private fun UsageExportDialog(history: List<HistoryPoint>, onDismiss: () -> Unit) {
    val title = appText(R.string.usage_export, "Export usage")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by rememberSaveable { mutableStateOf(UsageExport.Tools.name) }
    var sharing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    UsageDetailDialog(title, onDismiss, actions = {
        TextButton(enabled = !sharing, onClick = {
            sharing = true
            failed = false
            val export = UsageExport.valueOf(choice)
            scope.launch {
                try {
                    shareUsageFile(context, "${export.fileName}-", ".csv", "text/csv", title) { it.writeText(usageCsv(history, export)) }
                    onDismiss()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    failed = true
                } finally {
                    sharing = false
                }
            }
        }) { Text(appText(R.string.ui_share_09ca5, "Share")) }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceGroup(
                options = listOf(displayLabel("Tools") to UsageExport.Tools.name, displayLabel("Models") to UsageExport.Models.name),
                selected = choice,
                onSelect = { choice = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(appText(R.string.usage_export_detail, "A CSV file for spreadsheets with your daily tokens and cost in US dollars. It has no account, project or session names."),
                color = Muted, style = MaterialTheme.typography.bodySmall)
            if (failed) Text(appText(R.string.usage_export_failed, "The file couldn't be shared. Try again."), color = DangerText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
