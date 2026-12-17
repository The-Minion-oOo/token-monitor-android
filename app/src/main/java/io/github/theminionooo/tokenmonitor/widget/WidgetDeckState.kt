package io.github.theminionooo.tokenmonitor.widget

import io.github.theminionooo.tokenmonitor.domain.ModelNames
import io.github.theminionooo.tokenmonitor.data.protocol.decodeModelAliases

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import android.util.SizeF
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.SnapshotCache
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.resolveInterfaceTheme

internal data class WidgetDeckRenderState(
    val data: WidgetDeckData,
    val theme: InterfaceTheme,
    val size: SizeF,
)

internal data class WidgetSnapshot(val session: WidgetSession, val snapshot: HubSnapshot?, val modelNames: ModelNames = ModelNames())

/** Read and decode at most once for a batch of launcher updates. */
internal fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
    val store = SecureConnectionStore(context)
    val profileId = store.profiles().activeId ?: return WidgetSnapshot(WidgetSession(), null)
    val session = WidgetRuntime.session.takeIf { it.profileId == profileId } ?: WidgetSession()
    // During a Live or refresh session the in-memory snapshot is the newest one; skip decoding the disk cache on every frame.
    val cached = if ((session.enabled || session.refreshing) && session.snapshot != null) null else SnapshotCache(context, profileId).read()?.let { wire ->
        runCatching {
            HubProtocolParser.decodeSnapshot(
                wire.health,
                wire.stats,
                wire.devices,
                wire.history,
                wire.subscriptions,
                wire.capturedAt,
                fromCache = true,
            )
        }.getOrNull()
    }
    val latest = listOfNotNull(session.snapshot, cached).maxByOrNull { it.capturedAt }
    val failed = WidgetRefreshPreferences(context, profileId).record
    // Dashboard cache reads are always "stale" until network verification. Widgets instead
    // use the saved timestamp plus the persisted refresh outcome, as before this feature.
    val snapshot = latest?.let { it.copy(stale = failed.stale(it.capturedAt)) }
    // A completed quiet run supersedes an old explicit-session error. Failed quiet runs
    // use STALE rather than retaining an unrelated process-local OFFLINE message.
    val settled = snapshot != null && (failed.successAt >= snapshot.capturedAt || failed.stale(snapshot.capturedAt))
    val displayedSession = when {
        session.enabled || session.refreshing -> session
        failed.homeNetworkApprovalRequired -> session.copy(
            note = io.github.theminionooo.tokenmonitor.data.network.homeNetworkApprovalMessage,
            connectionFailed = false, homeNetworkApprovalRequired = true,
        )
        settled -> session.copy(note = null, connectionFailed = false)
        else -> session
    }
    val names = snapshot?.let { current ->
        store.readModelAliases(profileId)
            ?.let(::decodeModelAliases)?.takeIf { it.revision == current.stats.modelAliasRevision }?.resolver(current)
    } ?: ModelNames()
    return if (store.localActiveId() == profileId) WidgetSnapshot(displayedSession, snapshot, names)
        else WidgetSnapshot(WidgetSession(), null)
}

internal fun loadWidgetDeck(context: Context, widgetId: Int): WidgetDeckRenderState =
    loadWidgetDeck(context, widgetId, loadWidgetSnapshot(context))

internal fun loadWidgetDeck(context: Context, widgetId: Int, source: WidgetSnapshot): WidgetDeckRenderState {
    val display = DisplayPreferences(context).options.value
    val systemDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val theme = resolveInterfaceTheme(display.themeCode, display.followSystemTheme, systemDark)
    return WidgetDeckRenderState(
        data = prepareWidgetDeck(source.snapshot, source.session, displayOptions = display, modelNames = source.modelNames,
            use24Hour = DateFormat.is24HourFormat(context)),
        theme = theme,
        size = widgetDeckSize(context, widgetId),
    )
}

/** A launcher allocation, never smaller than the widget's declared minimum. */
internal fun deckAllocation(size: SizeF): SizeF = SizeF(size.width.coerceAtLeast(250f), size.height.coerceAtLeast(110f))

internal fun widgetDeckSize(context: Context, widgetId: Int): SizeF {
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return SizeF(320f, 180f)
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
    val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    val width = options.getInt(
        if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
        320,
    ).coerceAtLeast(250)
    val height = options.getInt(
        if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
        180,
    ).coerceAtLeast(110)
    return SizeF(width.toFloat(), height.toFloat())
}

internal object WidgetDeckPageState {
    private const val STORE = "widget_deck_pages"

    fun read(context: Context, widgetId: Int): WidgetDeckPage {
        val index = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getInt(widgetId.toString(), 0)
        return WidgetDeckPage.entries.getOrElse(index) { WidgetDeckPage.Overview }
    }

    fun move(context: Context, widgetId: Int, delta: Int): WidgetDeckPage {
        val current = read(context, widgetId).ordinal
        val next = Math.floorMod(current + delta, WidgetDeckPage.entries.size)
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putInt(widgetId.toString(), next).apply()
        return WidgetDeckPage.entries[next]
    }

    fun remove(context: Context, widgetIds: IntArray) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().apply {
            widgetIds.forEach { remove(it.toString()) }
        }.apply()
    }
}
