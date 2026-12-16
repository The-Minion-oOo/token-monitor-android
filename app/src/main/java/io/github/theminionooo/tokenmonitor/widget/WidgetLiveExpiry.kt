package io.github.theminionooo.tokenmonitor.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** The launcher can retain the last frame after process death. Clear it once at the Live deadline. */
internal object WidgetLiveExpiry {
    const val ACTION = "widget.REDRAW_AFTER_LIVE"

    fun schedule(context: Context, elapsedDeadline: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val redraw = pending(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarms.set(AlarmManager.ELAPSED_REALTIME, elapsedDeadline, redraw)
    }

    fun cancel(context: Context) {
        val redraw = pending(context, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(redraw)
        redraw.cancel()
    }

    private fun pending(context: Context, flags: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, Intent(context, UsageWidgetProvider::class.java).setAction(ACTION),
        flags or PendingIntent.FLAG_IMMUTABLE,
    )
}
