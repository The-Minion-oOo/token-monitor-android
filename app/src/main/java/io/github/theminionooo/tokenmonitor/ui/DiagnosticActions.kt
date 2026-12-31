package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import io.github.theminionooo.tokenmonitor.R
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences

@Composable
internal fun DiagnosticActions(state: HubRepositoryState, options: DisplayOptions) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    TextButton(onClick = {
        val background = WidgetRefreshPreferences(context)
        report = diagnosticReport(state, options, background.settings, background.record, Build.VERSION.SDK_INT)
        copied = false
    }) { Text(appText(R.string.ui_preview_diagnostic_report_7a3d8, "Preview diagnostic report")) }
    report?.let { text ->
        AppSheet(appText(R.string.ui_diagnostic_report_a0067, "Diagnostic report"), onDismiss = { report = null }, actions = {
            SheetActions {
                SheetButton(if (copied) appText(R.string.ui_copied_8e3df, "Copied") else appText(R.string.ui_copy_report_4ed25, "Copy report"), {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText(appText(R.string.ui_token_monitor_diagnostic_report_c6599, "Token Monitor diagnostic report"), text))
                    copied = true
                }, SheetButtonKind.Plain)
                SheetButton(appText(R.string.ui_share_report_682df, "Share report"), {
                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                    runCatching { context.startActivity(Intent.createChooser(share, null)) }
                })
            }
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(appText(R.string.ui_review_before_sharing_addresses_secrets_account_iden_2c7d3, "Review before sharing. Addresses, secrets, account identities, session text and cached payloads are excluded."), style = MaterialTheme.typography.bodySmall)
                SelectionContainer { Text(text, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
