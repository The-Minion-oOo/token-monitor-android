package io.github.theminionooo.tokenmonitor

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetHost
import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.core.content.res.ResourcesCompat
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.ui.AppLanguage
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.formatWidgetBoundary
import io.github.theminionooo.tokenmonitor.ui.widgetTimestampFormat
import io.github.theminionooo.tokenmonitor.widget.SwipeWidgetProvider
import io.github.theminionooo.tokenmonitor.widget.UsageWidgetProvider
import io.github.theminionooo.tokenmonitor.widget.WidgetLayout
import io.github.theminionooo.tokenmonitor.widget.WidgetDeckGrid
import io.github.theminionooo.tokenmonitor.widget.WidgetDeckPage
import io.github.theminionooo.tokenmonitor.widget.WidgetDeckPageState
import io.github.theminionooo.tokenmonitor.widget.WidgetDeckRenderer
import io.github.theminionooo.tokenmonitor.widget.WidgetSession
import io.github.theminionooo.tokenmonitor.widget.prepareWidgetDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class WidgetDeckDesignTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun asset(version: String, name: String): String =
        instrumentation.context.assets.open("protocol/$version/$name").bufferedReader().use { it.readText() }

    /** The dense showcase fixture: three tools, four models, four quota windows and 65 days of history. */
    private fun showcaseSnapshot() = HubProtocolParser.decodeSnapshot(
        showcase("health"),
        showcase("stats"),
        showcase("devices"),
        showcase("history"),
        showcase("subscriptions"),
        showcaseNow,
        false,
    )

    @Test fun localizedQuotaDatesAndSavedClockFitTheSmallestWidgets() {
        val now = Instant.parse("2026-12-15T16:05:00Z").toEpochMilli()
        val snapshot = showcaseSnapshot().copy(capturedAt = now)
        val languageMarkers = mapOf("en" to "Dec", "ja" to "12月", "ko" to "12월", "zh-CN" to "12月", "zh-TW" to "12月")
        val grid = WidgetDeckGrid.Limits
        val widths = listOf(grid.LEFT_RIGHT_EDGE - grid.LEFT_TEXT_X, WidgetDeckGrid.RIGHT - grid.RIGHT_TEXT_X)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.jetbrains_mono_regular)
            textSize = WidgetDeckGrid.Type.SECONDARY
        }
        val compactPaint = Paint(paint).apply { textSize = grid.MIN_RESET_SIZE }
        try {
            for (language in AppLanguage.choices.keys.filter(String::isNotBlank)) {
                val locale = Locale.forLanguageTag(language)
                val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
                AppLanguage.bind(localized)
                for (use24Hour in listOf(false, true)) {
                    val clockText = if (use24Hour) "16:05" else "4:05"
                    val data = prepareWidgetDeck(snapshot, WidgetSession(), now, ZoneOffset.UTC, locale, use24Hour = use24Hour)
                    languageMarkers[language]?.let { marker ->
                        assertTrue("$language ${data.statusDescription}", data.statusDescription.contains(marker) && data.statusDescription.contains(clockText))
                    }
                    for (group in data.limitGroups) {
                        for ((index, limit) in group.windows.withIndex()) {
                            val width = widths[index]
                            val label = limit.reset.fitting { paint.measureText(it) <= width }
                            assertTrue("$language quota label clips: $label", label.isNotBlank() && compactPaint.measureText(label) <= width)
                        }
                    }
                    for (kind in listOf("reset", "expiry", "mixed")) {
                        val boundary = formatWidgetBoundary("2026-12-31T23:59:00Z", kind,
                            widgetTimestampFormat(locale, ZoneOffset.UTC, use24Hour),
                            widgetTimestampFormat(locale, ZoneOffset.UTC, use24Hour, "Md"))
                        val label = boundary.fitting { paint.measureText(it) <= widths.first() }
                        val labelWidth = compactPaint.measureText(label)
                        assertTrue("$language $kind label clips at $labelWidth units: $label", labelWidth <= widths.first())
                    }
                    val large = WidgetLayout.Large
                    val largeSize = SizeF(large.width.toFloat(), large.height.toFloat())
                    val usage = UsageWidgetProvider.render(localized, snapshot, InterfaceTheme.Default, large,
                        size = largeSize, use24Hour = use24Hour).apply(localized, FrameLayout(localized))
                    layoutAtMost(usage, largeSize)
                    val resetIds = listOf(R.id.widget_cell_1_1_reset, R.id.widget_cell_1_2_reset, R.id.widget_cell_2_1_reset, R.id.widget_cell_2_2_reset)
                    val labels = resetIds.map { usage.findViewById<TextView>(it) }.filter { it.layout != null && it.text.isNotEmpty() }
                    assertTrue("$language Usage widget did not lay out the quota labels", labels.isNotEmpty())
                    for (line in labels) {
                        assertEquals("$language Usage widget label clips at ${line.width}px: ${line.text}", 0, line.layout.getEllipsisCount(0))
                    }
                    if (language in languageMarkers || language == "es") {
                        val size = SizeF(250f, 110f)
                        val bitmap = WidgetDeckRenderer.renderBitmap(localized, WidgetDeckPage.Limits, data, Palette.from(InterfaceTheme.Default), size)
                        try {
                            val suffix = if (use24Hour) "24h" else "12h"
                            localized.openFileOutput("widget-localized-limits-$language-$suffix.png", 0).use {
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                            }
                        } finally { bitmap.recycle() }
                    }
                }
            }
        } finally { AppLanguage.bind(context) }
    }

    private val showcaseNow = java.time.Instant.parse("2026-09-07T12:00:00Z").toEpochMilli()

    private fun showcase(name: String): String =
        instrumentation.context.assets.open("showcase/$name.json").bufferedReader().use { it.readText() }

    private fun snapshot(version: String = "v0.55.0") = HubProtocolParser.decodeSnapshot(
        asset("v0.54.0", "health.json"),
        asset(version, "stats.json"),
        asset("v0.54.0", "devices.json"),
        if (version == "v0.55.0") null else asset("v0.54.0", "history.json"),
        asset("v0.54.0", "subscriptions.json"),
        java.time.Instant.parse("2026-09-10T12:00:00Z").toEpochMilli(),
        false,
    )

    @Test fun providerAdvertisesASeparateManualFourPageDeck() {
        val info = AppWidgetManager.getInstance(context).installedProviders.single {
            it.provider == ComponentName(context, SwipeWidgetProvider::class.java)
        }
        assertEquals(4, info.targetCellWidth)
        assertEquals(2, info.targetCellHeight)
        assertEquals(250f, info.minWidth / context.resources.displayMetrics.density, 1f)
        assertEquals(110f, info.minHeight / context.resources.displayMetrics.density, 1f)
        assertEquals(0, info.updatePeriodMillis)
        assertEquals(R.layout.usage_widget_deck, info.initialLayout)
        assertEquals(R.layout.usage_widget_deck_preview, info.previewLayout)
        assertEquals(4, WidgetDeckPage.entries.size)
        assertEquals(listOf("Overview", "Limits", "Breakdown", "Activity"), WidgetDeckPage.entries.map { it.name })

        instrumentation.runOnMainSync {
            val preview = android.widget.RemoteViews(context.packageName, info.previewLayout).apply(context, FrameLayout(context))
            val previewSize = SizeF(250f, 110f)
            layoutAtMost(preview, previewSize)
            val density = context.resources.displayMetrics.density
            assertEquals((previewSize.width * density).toInt(), preview.width)
            assertEquals((previewSize.height * density).toInt(), preview.height)
            assertEquals(R.drawable.widget_sample_pages, info.previewImage)
            val picture = preview.findViewById<ImageView>(R.id.widget_sample).drawable
            assertEquals("The sample keeps the card's shape", WidgetDeckGrid.ASPECT, picture.intrinsicWidth / picture.intrinsicHeight.toFloat(), 0.01f)
            capture(preview, "widget-deck-picker-preview.png")
        }
    }

    /** Compose reads compact arc flags such as "0 01.5" that Android's own loader refuses, and the widgets use Android's. */
    @Test fun everyMarkLoadsOutsideCompose() {
        val broken = R.drawable::class.java.fields
            .filter { field -> listOf("upstream_", "view_", "device_", "action_").any(field.name::startsWith) }
            .filter { runCatching { checkNotNull(context.getDrawable(it.getInt(null))) }.isFailure }
        assertEquals(emptyList<String>(), broken.map { it.name })
    }

    @Test fun allPagesUseOneExactCanvasSize() {
        val state = io.github.theminionooo.tokenmonitor.widget.loadWidgetDeck(context, AppWidgetManager.INVALID_APPWIDGET_ID)
        instrumentation.runOnMainSync {
            val size = SizeF(320f, 180f)
            val sizes = WidgetDeckPage.entries.map { page ->
                val view = WidgetDeckRenderer.render(context, page, state.data, state.theme, size).apply(context, FrameLayout(context))
                layoutAtMost(view, size)
                val image = view.findViewById<ImageView>(R.id.swipe_page_bitmap)
                val bitmap = (image.drawable as BitmapDrawable).bitmap
                bitmap.width to bitmap.height
            }
            assertEquals(1, sizes.distinct().size)
            assertEquals(WidgetDeckRenderer.CARD_ASPECT, sizes.first().first / sizes.first().second.toFloat(), 0.01f)
            val density = context.resources.displayMetrics.density
            assertEquals("bitmap must render at launcher density", (size.width * density).roundToInt(), sizes.first().first)
        }
    }

    @Test fun pageStateCyclesInBothDirectionsAndWraps() {
        val widgetId = 8042
        WidgetDeckPageState.remove(context, intArrayOf(widgetId))
        assertEquals(WidgetDeckPage.Overview, WidgetDeckPageState.read(context, widgetId))
        assertEquals(WidgetDeckPage.Limits, WidgetDeckPageState.move(context, widgetId, 1))
        assertEquals(WidgetDeckPage.Overview, WidgetDeckPageState.move(context, widgetId, -1))
        assertEquals(WidgetDeckPage.Activity, WidgetDeckPageState.move(context, widgetId, -1))
        assertEquals(WidgetDeckPage.Overview, WidgetDeckPageState.move(context, widgetId, 1))
        WidgetDeckPageState.remove(context, intArrayOf(widgetId))
    }

    @Test fun hostedEdgeControlsCycleTheSingleCard() {
        check(context.packageName.endsWith(".preview"))
        fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command),
        ).use { it.readBytes() }
        val user = String(shell("am get-current-user")).trim().toInt()
        val host = AppWidgetHost(context, 5414)
        val manager = AppWidgetManager.getInstance(context)
        try {
            shell("appwidget grantbind --package ${context.packageName} --user $user")
            val widgetId = host.allocateAppWidgetId()
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 360)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 360)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 220)
            }
            assertTrue(manager.bindAppWidgetIdIfAllowed(widgetId, ComponentName(context, SwipeWidgetProvider::class.java), options))
            val provider = SwipeWidgetProvider()
            lateinit var view: android.appwidget.AppWidgetHostView
            instrumentation.runOnMainSync {
                host.startListening()
                provider.onUpdate(context, manager, intArrayOf(widgetId))
                view = host.createView(context, widgetId, manager.getAppWidgetInfo(widgetId))
            }

            fun description(): String {
                var value = ""
                instrumentation.runOnMainSync {
                    // The provider draws in the background, so the first frame may not be posted yet.
                    value = view.findViewById<ImageView>(R.id.swipe_page_bitmap)?.contentDescription?.toString().orEmpty()
                }
                return value
            }
            fun awaitPage(name: String) {
                val deadline = System.currentTimeMillis() + 3_000
                while (!description().contains(name, ignoreCase = true) && System.currentTimeMillis() < deadline) Thread.sleep(25)
                assertTrue("Hosted card did not show $name: ${description()}", description().contains(name, ignoreCase = true))
            }

            awaitPage("Overview")
            instrumentation.runOnMainSync { view.findViewById<View>(R.id.swipe_page_next).performClick() }
            awaitPage("Limits")
            instrumentation.runOnMainSync { view.findViewById<View>(R.id.swipe_page_previous).performClick() }
            awaitPage("Overview")
        } finally {
            instrumentation.runOnMainSync { host.stopListening(); host.deleteHost() }
            shell("appwidget revokebind --package ${context.packageName} --user $user")
        }
    }


    @Test fun sparseBreakdownRowsStayAtTheTopOfTheCard() {
        val now = showcaseNow
        val full = prepareWidgetDeck(
            showcaseSnapshot(),
            WidgetSession(enabled = true, connected = true, expiresAt = now + 3_600_000L),
            now = now,
        )
        val sparse = full.copy(tools = full.tools.take(1), models = full.models.take(1))
        instrumentation.runOnMainSync {
            val views = WidgetDeckRenderer.render(context, WidgetDeckPage.Breakdown, sparse, InterfaceTheme.Default, SizeF(320f, 180f))
            val view = views.apply(context, FrameLayout(context))
            layoutAtMost(view, SizeF(320f, 180f))
            val bitmap = (view.findViewById<ImageView>(R.id.swipe_page_bitmap).drawable as BitmapDrawable).bitmap
            assertEquals(WidgetDeckRenderer.CARD_ASPECT, bitmap.width / bitmap.height.toFloat(), 0.01f)
            assertTrue(view.findViewById<ImageView>(R.id.swipe_page_bitmap).contentDescription.contains("Breakdown", ignoreCase = true))
            capture(view, "widget-deck-breakdown-sparse.png")
        }
    }

    @Test fun allPagesRenderAtMediumAndLargeSizesInBothThemes() {
        val now = showcaseNow
        val data = prepareWidgetDeck(
            showcaseSnapshot(),
            WidgetSession(enabled = true, connected = true, expiresAt = now + 3_600_000L),
            now = now,
        )
        assertEquals("the gallery fixture must be dense", 3, data.tools.size)
        assertEquals(4, data.models.size)
        assertEquals(2, data.limitGroups.size)
        assertEquals(7, data.week.size)
        instrumentation.runOnMainSync {
            for (theme in listOf(InterfaceTheme.Default, InterfaceTheme.Obsidian, InterfaceTheme.Porcelain,
                InterfaceTheme.fromCode("TM2-B7EAD4-303438-EEF5FB-A3ADBB-FF6688")!!)) {
                // The last two are taller and wider than the card, so the targets must follow the fitted card.
                for (size in listOf(SizeF(250f, 110f), SizeF(320f, 180f), SizeF(360f, 220f), SizeF(370f, 340f), SizeF(500f, 180f))) {
                    val renderedSizes = mutableListOf<Pair<Int, Int>>()
                    for (page in WidgetDeckPage.entries) {
                        val view = WidgetDeckRenderer.render(context, page, data, theme, size).apply(context, FrameLayout(context))
                        layout(view, size)
                        val image = view.findViewById<ImageView>(R.id.swipe_page_bitmap)
                        val bitmap = (image.drawable as BitmapDrawable).bitmap
                        assertTrue(image.contentDescription.contains(context.getString(page.subtitle)))
                        assertEquals(WidgetDeckRenderer.CARD_ASPECT, bitmap.width / bitmap.height.toFloat(), 0.01f)
                        assertEquals("rounded card corners must remain transparent", 0, android.graphics.Color.alpha(bitmap.getPixel(0, 0)))
                        assertInside(view, R.id.widget_refresh, size)
                        assertInside(view, R.id.widget_live, size)
                        assertInside(view, R.id.swipe_page_previous, size)
                        assertInside(view, R.id.swipe_page_next, size)
                        val header = WidgetDeckGrid.Header
                        assertCovers(view, R.id.widget_refresh, size, header.refreshX(header.isSmall(WidgetDeckRenderer.frameSize(size).width), 80f) + header.REFRESH_SIZE / 2f, header.REFRESH_Y + header.REFRESH_SIZE / 2f)
                        assertCovers(view, R.id.widget_live, size, header.TOGGLE_LEFT + header.TOGGLE_WIDTH / 2f, header.TOGGLE_TOP + header.TOGGLE_HEIGHT / 2f)
                        assertCovers(view, R.id.swipe_page_previous, size, header.CHEVRON_LEFT_X, header.CHEVRON_Y)
                        assertCovers(view, R.id.swipe_page_next, size, header.CHEVRON_RIGHT_X, header.CHEVRON_Y)
                        val density = context.resources.displayMetrics.density
                        val card = view.findViewById<View>(R.id.swipe_card)
                        assertEquals(view.width, card.width)
                        assertEquals(view.height, card.height)
                        renderedSizes += view.width to view.height
                        for (id in listOf(R.id.widget_refresh, R.id.widget_live, R.id.swipe_page_previous, R.id.swipe_page_next)) {
                            val control = view.findViewById<View>(id)
                            assertTrue("$page $size control $id is narrower than 48dp", control.width >= 48 * density - 1)
                            assertTrue("$page $size control $id is shorter than 48dp", control.height >= 48 * density - 1)
                            assertTrue("$page $size control $id needs an accessibility label", !control.contentDescription.isNullOrBlank())
                        }
                        // A launcher updates the views it has, which must not pile up a second set of controls.
                        WidgetDeckRenderer.render(context, page, data, theme, size).reapply(context, view)
                        layout(view, size)
                        assertEquals(1, view.findViewById<android.view.ViewGroup>(R.id.swipe_controls).childCount)
                        capture(view, "widget-deck-${page.name.lowercase()}-${InterfaceTheme.idOf(theme)}-${size.width.toInt()}x${size.height.toInt()}.png")
                        if (size == SizeF(360f, 220f) && theme in listOf(InterfaceTheme.Default, InterfaceTheme.Porcelain)) {
                            val stale = prepareWidgetDeck(showcaseSnapshot().copy(stale = true), WidgetSession(), showcaseNow)
                            val staleView = WidgetDeckRenderer.render(context, page, stale, theme, size).apply(context, FrameLayout(context))
                            layout(staleView, size)
                            capture(staleView, "widget-background-stale-${page.name.lowercase()}-${InterfaceTheme.idOf(theme)}.png")
                        }
                    }
                    assertEquals("pages changed canvas size for $theme at $size: $renderedSizes", 1, renderedSizes.distinct().size)
                }
            }
        }
    }

    @Test fun unpricedShowcaseKeepsTheCardAndAccessibleCosts() {
        val original = showcaseSnapshot()
        val today = original.today.copy(unpricedTokens = 400,
            clientUnpricedTokens = mapOf("codex" to 400), modelUnpricedTokens = mapOf("gpt-5.6-sol" to 400))
        val snapshot = original.copy(stats = original.stats.copy(periods = original.stats.periods + ("today" to today)))
        val data = prepareWidgetDeck(snapshot, WidgetSession(enabled = true, connected = true, expiresAt = showcaseNow + 3_600_000), now = showcaseNow)
        instrumentation.runOnMainSync {
            for (page in listOf(WidgetDeckPage.Overview, WidgetDeckPage.Breakdown, WidgetDeckPage.Activity)) {
                val size = SizeF(320f, 180f)
                val view = WidgetDeckRenderer.render(context, page, data, InterfaceTheme.Default, size).apply(context, FrameLayout(context))
                layout(view, size)
                val image = view.findViewById<ImageView>(R.id.swipe_page_bitmap)
                assertTrue("$page must describe incomplete prices", image.contentDescription.contains("unpriced"))
                capture(view, "widget-unpriced-${page.name.lowercase()}.png")
            }
            val usageView = io.github.theminionooo.tokenmonitor.widget.UsageWidgetProvider.render(
                context, snapshot, InterfaceTheme.Default, io.github.theminionooo.tokenmonitor.widget.WidgetLayout.Large,
                size = SizeF(360f, 400f),
            ).apply(context, FrameLayout(context))
            layout(usageView, SizeF(360f, 400f))
            assertTrue(usageView.findViewById<TextView>(R.id.widget_cost).contentDescription.contains("400 unpriced"))
            assertTrue(usageView.findViewById<TextView>(R.id.widget_chart_total).contentDescription.contains("unpriced"))
            capture(usageView, "usage-widget-unpriced.png")
        }
    }

    @Test fun v054AndSavedEmptyOfflineAndStaleStatesRemainTruthful() {
        val old = snapshot("v0.54.0")
        assertTrue(!old.today.throughputAvailable)
        val saved = prepareWidgetDeck(old, WidgetSession(), now = old.capturedAt)
        val stale = prepareWidgetDeck(old, WidgetSession(), now = old.capturedAt + (old.stats.staleAfterMs ?: 300_000L) + 1)
        val offline = prepareWidgetDeck(old, WidgetSession(note = "Connection refused", connectionFailed = true), now = old.capturedAt)
        val empty = prepareWidgetDeck(null, WidgetSession(), now = old.capturedAt)
        assertEquals("SAVED", saved.status)
        assertEquals("STALE", stale.status)
        assertEquals("OFFLINE", offline.status)
        assertEquals("NO DATA", empty.status)
        instrumentation.runOnMainSync {
            listOf(saved, stale, offline).forEach { data ->
                val view = WidgetDeckRenderer.render(context, WidgetDeckPage.Overview, data, InterfaceTheme.Default, SizeF(320f, 220f)).apply(context, FrameLayout(context))
                layout(view, SizeF(320f, 220f))
                assertTrue(view.findViewById<ImageView>(R.id.swipe_page_bitmap).contentDescription.contains(data.status, ignoreCase = true))
                capture(view, "widget-deck-overview-${data.status.lowercase()}.png")
            }
            val emptyView = WidgetDeckRenderer.render(context, WidgetDeckPage.Overview, empty, InterfaceTheme.Default, SizeF(320f, 220f)).apply(context, FrameLayout(context))
            layout(emptyView, SizeF(320f, 220f))
            assertTrue(emptyView.findViewById<ImageView>(R.id.swipe_page_bitmap).contentDescription.contains("No data", ignoreCase = true))
            capture(emptyView, "widget-deck-overview-empty.png")
        }
    }

    private fun layout(view: View, size: SizeF) {
        val density = context.resources.displayMetrics.density
        val width = (size.width * density).toInt()
        val height = (size.height * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
    }

    private fun layoutAtMost(view: View, size: SizeF) {
        val density = context.resources.displayMetrics.density
        val width = (size.width * density).toInt()
        val height = (size.height * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    private fun assertInside(root: View, id: Int, size: SizeF) {
        val density = context.resources.displayMetrics.density
        val child = root.findViewById<View>(id)
        assertTrue("control $id is missing", child != null)
        val bounds = android.graphics.Rect()
        child.getDrawingRect(bounds)
        (root as android.view.ViewGroup).offsetDescendantRectToMyCoords(child, bounds)
        assertTrue("control $id is clipped: $bounds", bounds.left >= 0 && bounds.top >= 0)
        assertTrue("control $id is clipped: $bounds", bounds.right <= size.width * density && bounds.bottom <= size.height * density)
    }

    /** The control drawn at card units ([x], [y]) must sit inside the transparent target [id]. */
    private fun assertCovers(root: View, id: Int, size: SizeF, x: Float, y: Float) {
        val density = context.resources.displayMetrics.density
        val frame = WidgetDeckRenderer.frameSize(size)
        val unit = frame.width / WidgetDeckGrid.WIDTH * density
        val pointX = ((size.width - frame.width) / 2f * density + x * unit).toInt()
        val pointY = ((size.height - frame.height) / 2f * density + y * unit).toInt()
        val child = root.findViewById<View>(id)
        val bounds = android.graphics.Rect()
        child.getDrawingRect(bounds)
        (root as android.view.ViewGroup).offsetDescendantRectToMyCoords(child, bounds)
        assertTrue("control $id at $size does not cover its drawn mark ($pointX, $pointY): $bounds", bounds.contains(pointX, pointY))
    }

    private fun capture(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        context.openFileOutput(name, 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
