package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.R

/** Translate only known local display keys, never names or text received from a Hub. */
internal fun displayLabel(key: String): String = when (key) {
    "Home" -> appText(R.string.label_home, "Home")
    "Tools" -> appText(R.string.label_tools, "Tools")
    "Models" -> appText(R.string.label_models, "Models")
    "Sessions" -> appText(R.string.label_sessions, "Sessions")
    "Devices" -> appText(R.string.label_devices, "Devices")
    "Activity" -> appText(R.string.label_activity, "Activity")
    "Limits" -> appText(R.string.label_limits, "Limits")
    "Status" -> appText(R.string.label_status, "Status")
    "Projects" -> appText(R.string.label_projects, "Projects")
    "Trends" -> appText(R.string.label_trends, "Trends")
    "Live Flow" -> appText(R.string.label_live_flow, "Live Flow")
    "Leaderboard" -> appText(R.string.label_leaderboard, "Leaderboard")
    "Settings" -> appText(R.string.label_settings, "Settings")
    "DAY" -> appText(R.string.label_day, "DAY")
    "MONTH" -> appText(R.string.label_month, "MONTH")
    "YDAY" -> appText(R.string.label_yday, "YDAY")
    "WEEK" -> appText(R.string.label_week, "WEEK")
    "TOTAL" -> appText(R.string.label_total, "TOTAL")
    "7 DAYS" -> appText(R.string.ui_7_days_ba6e9, "7 DAYS")
    "30 DAYS" -> appText(R.string.ui_30_days_f1f09, "30 DAYS")
    "Today" -> appText(R.string.label_today, "Today")
    "This month" -> appText(R.string.label_this_month, "This month")
    "Yesterday" -> appText(R.string.label_yesterday, "Yesterday")
    "This week" -> appText(R.string.label_this_week, "This week")
    "Last 7 days" -> appText(R.string.label_last_7_days, "Last 7 days")
    "Last 30 days" -> appText(R.string.label_last_30_days, "Last 30 days")
    "System" -> appText(R.string.label_system, "System")
    "On" -> appText(R.string.label_on, "On")
    "Off" -> appText(R.string.label_off, "Off")
    "Compact" -> appText(R.string.label_compact, "Compact")
    "Comfortable" -> appText(R.string.label_comfortable, "Comfortable")
    "Large" -> appText(R.string.label_large, "Large")
    "Remaining" -> appText(R.string.label_remaining, "Remaining")
    "Used" -> appText(R.string.label_used, "Used")
    "Tokens" -> appText(R.string.label_tokens, "Tokens")
    "Cost" -> appText(R.string.label_cost, "Cost")
    "Speed" -> appText(R.string.label_speed, "Speed")
    "Burn" -> appText(R.string.label_burn, "Burn")
    "Home Wi-Fi" -> appText(R.string.label_home_wi_fi, "Home Wi-Fi")
    "Internet (HTTPS)" -> appText(R.string.label_internet_https, "Internet (HTTPS)")
    "Private network" -> appText(R.string.label_private_network, "Private network")
    "Tailscale" -> appText(R.string.label_tailscale, "Tailscale")
    "Hub" -> appText(R.string.ui_polish_section_hub, "Hub")
    "LIVE" -> appText(R.string.label_live, "LIVE")
    "CONNECTING" -> appText(R.string.label_connecting, "CONNECTING")
    "UPDATING" -> appText(R.string.label_updating, "UPDATING")
    "STALE" -> appText(R.string.label_stale, "STALE")
    "SAVED" -> appText(R.string.label_saved, "SAVED")
    "OFFLINE" -> appText(R.string.label_offline, "OFFLINE")
    "OPEN APP" -> appText(R.string.ui_open_app_46274, "OPEN APP")
    "NO DATA" -> appText(R.string.label_no_data, "NO DATA")
    else -> key
}

/** Theme chip and summary names: Default, Light, Dark and Custom are words, Obsidian and Porcelain are names and stay. */
internal fun themeLabel(id: String): String = when (id) {
    "default" -> appText(R.string.ui_r2_theme_default, "Default")
    "light" -> appText(R.string.ui_theme_light, "Light")
    "dark" -> appText(R.string.ui_theme_dark, "Dark")
    "colorful" -> appText(R.string.theme_colorful, "Colorful")
    "custom" -> appText(R.string.ui_r2_theme_custom, "Custom")
    else -> id.replaceFirstChar { it.titlecase(java.util.Locale.US) }
}
