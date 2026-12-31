package io.github.theminionooo.tokenmonitor.ui

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import io.github.theminionooo.tokenmonitor.BuildConfig
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import java.net.URLEncoder

private const val newIssueUrl = "https://github.com/The-Minion-oOo/token-monitor-android/issues/new"
internal const val featureRequestUrl = "$newIssueUrl?template=feature_request.yml"

/** The bug form with its version fields started. Nothing about the Hub, the usage or the phone's model goes into the address. */
internal fun bugReportUrl(app: String, android: String): String {
    fun field(value: String) = URLEncoder.encode(value, "UTF-8")
    return "$newIssueUrl?template=bug_report.yml&version=${field("Android app $app, desktop ")}&device=${field("Android $android, ")}"
}

@Composable
internal fun HelpSettings(state: HubRepositoryState, options: DisplayOptions) {
    val browser = LocalUriHandler.current
    SettingsGroup(appText(R.string.help_title, "Help and feedback"), icon = R.drawable.settings_help, summary = appText(R.string.help_summary, "Report a bug or suggest a feature")) {
        val bug = bugReportUrl("${BuildConfig.VERSION_NAME} r${BuildConfig.VERSION_CODE % 1000}", Build.VERSION.RELEASE)
        OutlinedButton(onClick = { runCatching { browser.openUri(bug) } }, modifier = Modifier.fillMaxWidth()) { Text(appText(R.string.help_bug, "Report a bug")) }
        OutlinedButton(onClick = { runCatching { browser.openUri(featureRequestUrl) } }, modifier = Modifier.fillMaxWidth()) { Text(appText(R.string.help_idea, "Suggest a feature")) }
        Text(appText(R.string.help_note, "These open a form on GitHub. You need a free GitHub account, and what you post is public. The app fills in only its own version and your Android version, and nothing is sent until you submit it."),
            color = Muted, style = MaterialTheme.typography.bodySmall)
        DiagnosticActions(state, options)
    }
}
