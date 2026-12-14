package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.ModelNames

import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage

internal fun SessionUsage.matchesSearch(query: String, showTitles: Boolean, names: ModelNames = ModelNames()): Boolean {
    val text = query.trim()
    if (text.isEmpty()) return true
    val fields = listOf(id, projectLabel, client, client.displayName()) + modelNames + modelNames.map(names::name) +
        listOfNotNull(latestModel, latestModel?.let(names::name)) +
        if (showTitles) listOf(title) else emptyList()
    return fields.any { it.contains(text, ignoreCase = true) }
}

internal fun ProjectUsage.matchesSearch(query: String): Boolean {
    val text = query.trim()
    return text.isEmpty() || (listOf(id, label) + clients.keys + clients.keys.map { it.displayName() } + models.keys)
        .any { it.contains(text, ignoreCase = true) }
}

internal fun usageListEmptyMessage(sessions: Boolean, period: DashboardPeriod, searching: Boolean): String {
    val periodName = period.label.lowercase(AppLanguage.locale())
    return when {
        period.statsKey == null && sessions -> appText(R.string.ui_r2_sessions_day_month_total_only, "The Hub reports sessions for Day, Month, and Total only.")
        period.statsKey == null -> appText(R.string.ui_r2_projects_day_month_total_only, "The Hub reports projects for Day, Month, and Total only.")
        searching && sessions -> appText(R.string.ui_r2_no_sessions_match_search, "No sessions match this search.")
        searching -> appText(R.string.ui_r2_no_projects_match_search, "No projects match this search.")
        sessions -> appText(R.string.ui_r2_no_session_detail_for_period, "No session detail is available for %1\$s.", periodName)
        else -> appText(R.string.ui_r2_no_project_attribution_for_period, "No project attribution is available for %1\$s.", periodName)
    }
}
