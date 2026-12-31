package io.github.theminionooo.tokenmonitor.data.storage

import android.content.Context
import androidx.core.content.edit
import java.io.IOException

internal enum class WidgetRefreshInterval(val minutes: Int) {
    Off(0), Thirty(30), Sixty(60);

    val label: String get() = if (this == Off) io.github.theminionooo.tokenmonitor.ui.displayLabel("Off")
        else io.github.theminionooo.tokenmonitor.ui.appText(io.github.theminionooo.tokenmonitor.R.string.ui_r2_every_n_minutes, "Every %1\$s minutes", minutes)
    companion object {
        fun fromMinutes(minutes: Int) = entries.firstOrNull { it.minutes == minutes } ?: Off
    }
}

internal data class WidgetRefreshSettings(
    val interval: WidgetRefreshInterval = WidgetRefreshInterval.Off,
    val wifiOnly: Boolean = true,
)

internal data class WidgetRefreshRecord(
    val successAt: Long = 0,
    val failureAt: Long = 0,
    val secretRejected: Boolean = false,
    val receivedBytes: Long = 0,
    val completed: Boolean = false,
    val homeNetworkApprovalRequired: Boolean = false,
) {
    fun stale(capturedAt: Long): Boolean = failureAt > 0 && failureAt >= capturedAt && failureAt > successAt
}

/** Non-secret consent and run metadata; no URLs, credentials or response bodies. */
internal class WidgetRefreshPreferences(
    context: Context,
    profileId: String = SecureConnectionStore(context.applicationContext).localActiveId() ?: LEGACY_HUB_PROFILE,
) {
    init { require(validHubProfileId(profileId)) }
    private val name = if (profileId == LEGACY_HUB_PROFILE) "widget_refresh" else "widget_refresh_$profileId"
    val preferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    val settings get() = WidgetRefreshSettings(
        WidgetRefreshInterval.fromMinutes(preferences.getInt("minutes", 0)),
        preferences.getBoolean("wifi_only", true),
    )
    val record get() = WidgetRefreshRecord(
        preferences.getLong("success_at", 0), preferences.getLong("failure_at", 0),
        preferences.getBoolean("rejected", false), preferences.getLong("received_bytes", 0), preferences.getBoolean("completed", false),
        preferences.getBoolean("home_network_approval_required", false),
    )
    fun save(settings: WidgetRefreshSettings) = preferences.edit {
        putInt("minutes", settings.interval.minutes); putBoolean("wifi_only", settings.wifiOnly)
    }
    fun success(at: Long) = preferences.edit {
        putLong("success_at", maxOf(at, record.successAt))
        // A queued older cache write cannot forgive a later authentication failure.
        if (at >= record.failureAt) {
            remove("rejected")
            remove("home_network_approval_required")
        }
    }
    fun failure(at: Long, rejected: Boolean, approvalRequired: Boolean = false) = preferences.edit(commit = true) {
        putBoolean("home_network_approval_required", approvalRequired)
        putLong("failure_at", at)
        if (rejected) putBoolean("rejected", true)
    }
    fun traffic(bytes: Long, completed: Boolean) = preferences.edit {
        putLong("received_bytes", bytes); putBoolean("completed", completed)
    }
    fun clearRecord() = preferences.edit(commit = true) {
        remove("success_at"); remove("failure_at"); remove("rejected"); remove("received_bytes"); remove("completed"); remove("home_network_approval_required")
    }
    fun clear() = preferences.edit(commit = true) { clear() }

    companion object {
        private val profileFile = Regex("widget_refresh_([a-f0-9]{32})\\.xml(?:\\.bak)?")

        fun clearSavedHubs(context: Context) {
            val directory = context.dataDir.resolve("shared_prefs")
            val names = if (directory.exists()) directory.list() ?: throw IOException("Could not list widget refresh settings.")
                else emptyArray()
            val ids = names.mapNotNull { name ->
                profileFile.matchEntire(name)?.groupValues?.get(1)
            }.toSet()
            for (id in ids + LEGACY_HUB_PROFILE) {
                if (!WidgetRefreshPreferences(context, id).preferences.edit().clear().commit()) {
                    throw IOException("Could not clear widget refresh settings.")
                }
            }
        }
    }
}
