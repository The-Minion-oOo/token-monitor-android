package io.github.theminionooo.tokenmonitor

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryPool
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.SnapshotCache
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.widget.*
import org.junit.Assert.*
import org.junit.Test
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class WidgetControlsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private fun asset(name: String) = instrumentation.context.assets.open("protocol/v0.54.0/$name").bufferedReader().use { it.readText() }

    @Test fun stopWhileLiveIsStartingDoesNotRequestTheSavedHub() {
        check(context.packageName.endsWith(".preview"))
        grantFixtureNetworkAccess()
        val address = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }.hostAddress
        val store = SecureConnectionStore(context)
        ServerSocket(0).use { server ->
            server.soTimeout = 3_500
            try {
                store.save(confirmedFixtureHub(context, "http://$address:${server.localPort}", "synthetic-test"))
                instrumentation.runOnMainSync {
                    WidgetLiveService.start(context, WidgetLiveService.ACTION_LIVE)
                    WidgetLiveService.stop(context)
                }
                assertThrows(java.net.SocketTimeoutException::class.java) { server.accept().close() }
                assertFalse(WidgetRuntime.session.enabled)
                assertFalse(WidgetRuntime.session.refreshing)
            } finally {
                instrumentation.runOnMainSync { WidgetLiveService.stop(context) }
                store.clear()
            }
        }
    }

    @Test fun fullDigitsRollOnChangeAndReducedMotionStaysStill() {
        val snapshot = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"), asset("devices.json"), asset("history.json"), asset("subscriptions.json"), System.currentTimeMillis(), false)
        instrumentation.runOnMainSync {
            val first = CounterFrame(snapshot.today.totalTokens)
            val initial = UsageWidgetProvider.render(context, snapshot, InterfaceTheme.Default, WidgetLayout.Large, first, true)
            val view = initial.apply(context, FrameLayout(context))
            val next = snapshot.copy(stats = snapshot.stats.copy(periods = snapshot.stats.periods + ("today" to snapshot.today.copy(totalTokens = 3_474_544))))
            val changed = counterFrame(first, next.today.totalTokens)
            UsageWidgetProvider.render(context, next, InterfaceTheme.Default, WidgetLayout.Large, changed, true).reapply(context, view)
            val counter = view.findViewById<ViewFlipper>(R.id.widget_counter)
            assertEquals(1, counter.displayedChild)
            assertEquals("3,474,544", (counter.currentView as TextView).text.toString())
            assertNotNull(counter.inAnimation)
            assertEquals(280, counter.inAnimation.duration)
            val steady = counterFrame(changed, next.today.totalTokens)
            assertFalse(steady.changed)
            UsageWidgetProvider.render(context, next, InterfaceTheme.Default, WidgetLayout.Large, steady, false).reapply(context, view)
            assertEquals(View.GONE, counter.visibility)
            assertEquals("3,474,544", view.findViewById<TextView>(R.id.widget_tokens).text.toString())
            assertEquals("9,223,372,036,854,775,807", widgetTokens(Long.MAX_VALUE))
            val density = context.resources.displayMetrics.density
            val width = (390 * density).toInt()
            val height = (440 * density).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            drawWidget(view, bitmap)
            context.openFileOutput("widget-render.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun narrowWidgetsNeverCutTheirWords() {
        val at = java.time.LocalDateTime.of(2026, 9, 7, 22, 48).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val snapshot = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"), asset("devices.json"), asset("history.json"), asset("subscriptions.json"), at, false)
        val expires = System.currentTimeMillis() + 3_000_000
        val states = listOf(
            "saved" to (snapshot to WidgetSession()),
            "live" to (snapshot to WidgetSession(enabled = true, connected = true, expiresAt = expires)),
            "connecting" to (snapshot to WidgetSession(enabled = true, expiresAt = expires)),
            "updating" to (snapshot to WidgetSession(refreshing = true)),
            "stale" to (snapshot.copy(stale = true) to WidgetSession()),
            "offline" to (snapshot to WidgetSession(connectionFailed = true)),
            "open app" to (snapshot to WidgetSession(homeNetworkApprovalRequired = true)),
            "no limits" to (snapshot.copy(stats = snapshot.stats.copy(limits = snapshot.stats.limits.copy(providers = emptyList()))) to WidgetSession()),
            "no data" to (null to WidgetSession()),
            "waiting" to (null to WidgetSession(enabled = true, expiresAt = expires)),
            "no data, open app" to (null to WidgetSession(homeNetworkApprovalRequired = true)),
        )
        val lines = listOf(R.id.widget_title, R.id.widget_status, R.id.widget_empty_title, R.id.widget_empty_detail, R.id.widget_date, R.id.widget_cost, R.id.widget_tools_legend, R.id.widget_provider_1, R.id.widget_provider_2, R.id.widget_no_limits, R.id.widget_time)
        val cut = mutableListOf<String>()
        instrumentation.runOnMainSync { try {
            for (language in io.github.theminionooo.tokenmonitor.ui.AppLanguage.choices.keys.filter(String::isNotBlank)) for (scale in listOf(1f, 1.3f)) {
                val sized = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply {
                    setLocales(android.os.LocaleList.forLanguageTags(language)); fontScale = scale
                })
                io.github.theminionooo.tokenmonitor.ui.AppLanguage.bind(sized)
                val density = sized.resources.displayMetrics.density
                for ((width, height) in listOf(110 to 110, 110 to 240, 110 to 160, 130 to 160, 150 to 160, 160 to 160, 170 to 180, 190 to 190)) for ((state, shown) in states) {
                    val (figures, session) = shown
                    val size = android.util.SizeF(width.toFloat(), height.toFloat())
                    val view = UsageWidgetProvider.render(sized, figures, InterfaceTheme.Default, widgetLayout(width, height, scale), session = session, size = size, now = at, use24Hour = false)
                        .apply(sized, FrameLayout(sized))
                    view.measure(View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    for (line in lines.mapNotNull { view.findViewById<TextView>(it) }) {
                        if (generateSequence<Any>(line) { (it as? View)?.parent }.any { (it as? View)?.visibility == View.GONE }) continue
                        val drawn = line.layout ?: continue
                        if ("…" in line.text || (0 until drawn.lineCount).any { drawn.getEllipsisCount(it) > 0 }) cut += "$language x$scale ${width}x$height $state: ${line.text}"
                        // Android breaks Korean between syllables, and one Tamil word is wider than the narrowest widget at large text.
                        if (line.id == R.id.widget_no_limits && language != "ko" && scale == 1f && ' ' in line.text && (1 until drawn.lineCount).any { !line.text[drawn.getLineStart(it) - 1].isWhitespace() })
                            cut += "$language x$scale ${width}x$height breaks a word: ${line.text}"
                    }
                    for (id in listOf(R.id.widget_percent_1, R.id.widget_percent_2)) view.findViewById<TextView>(id)?.let { assertTrue("The % needs room at its edge", it.paddingEnd >= density.toInt()) }
                    val toggle = view.findViewById<View>(R.id.widget_live_container)
                    if (toggle.visibility == View.VISIBLE) assertTrue("$language x$scale ${width}x$height $state pushes the toggle out: ${toggle.right}",
                        toggle.right <= view.width - view.findViewById<View>(R.id.widget_root).paddingRight * 2 + density)
                    view.findViewById<View>(R.id.widget_footer)?.takeIf { state == "no limits" && it.visibility == View.VISIBLE }?.let { footer ->
                        val bounds = android.graphics.Rect(0, 0, footer.width, footer.height)
                        (view as android.view.ViewGroup).offsetDescendantRectToMyCoords(footer, bounds)
                        assertTrue("$language x$scale ${width}x$height: the no-limits line pushes the footer out", bounds.bottom <= view.height)
                    }
                    if (state == "saved" && height >= 150) assertTrue("The reading time is missing at ${width}x$height in $language", "10:48" in view.findViewById<TextView>(R.id.widget_time).text)
                }
            }
        } finally { io.github.theminionooo.tokenmonitor.ui.AppLanguage.bind(context) } }
        assertEquals(emptyList<String>(), cut)
    }

    @Test fun theFigureStaysInPlaceWithoutLimits() {
        val source = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"), asset("devices.json"), asset("history.json"), asset("subscriptions.json"), System.currentTimeMillis(), false)
        val limits = source.stats.limits
        val one = source.copy(stats = source.stats.copy(limits = limits.copy(providers = limits.providers.take(1))))
        val none = source.copy(stats = source.stats.copy(limits = limits.copy(providers = emptyList())))
        instrumentation.runOnMainSync {
            val density = context.resources.displayMetrics.density
            for ((width, height) in listOf(150 to 216, 150 to 221, 170 to 216, 110 to 240, 160 to 260)) {
                val (with, without) = listOf(one, none).map { shown ->
                    val view = UsageWidgetProvider.render(context, shown, InterfaceTheme.Default, widgetLayout(width, height, 1f), size = android.util.SizeF(width.toFloat(), height.toFloat())).apply(context, FrameLayout(context))
                    view.measure(View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    listOf(R.id.widget_cost, R.id.widget_tools, R.id.widget_footer).map { id ->
                        android.graphics.Rect().also { view.findViewById<View>(id).getDrawingRect(it); (view as android.view.ViewGroup).offsetDescendantRectToMyCoords(view.findViewById(id), it) }.run { top to bottom }
                    }
                }
                // A row's parts round to pixels one by one, so the two may differ by one.
                with.zip(without).forEach { (a, b) -> assertTrue("${width}x$height moved from $a to $b", kotlin.math.abs(a.first - b.first) <= 1 && kotlin.math.abs(a.second - b.second) <= 1) }
            }
        }
    }

    @Test fun theFigureStaysLargeAtEveryHeight() {
        val source = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"), asset("devices.json"), asset("history.json"), asset("subscriptions.json"), System.currentTimeMillis(), false)
        val snapshot = source.copy(stats = source.stats.copy(periods = source.stats.periods + ("today" to source.today.copy(totalTokens = 491_410_712))))
        val small = mutableListOf<String>()
        instrumentation.runOnMainSync {
            for (scale in listOf(1f, 1.3f)) {
                val sized = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { fontScale = scale })
                val density = sized.resources.displayMetrics.density
                for (width in listOf(150, 180, 220)) for (height in 150..260 step 2) {
                    val view = UsageWidgetProvider.render(sized, snapshot, InterfaceTheme.Default, widgetLayout(width, height, scale), size = android.util.SizeF(width.toFloat(), height.toFloat())).apply(sized, FrameLayout(sized))
                    view.measure(View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    val figure = view.findViewById<TextView>(R.id.widget_tokens).textSize / density
                    if (figure < 19f) small += "x$scale ${width}x$height: $figure"
                }
            }
        }
        assertEquals(emptyList<String>(), small)
    }

    @Test fun controlsFitAtMinimumSizesWithLargeTextAndLongCounts() {
        val source = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"), asset("devices.json"), asset("history.json"), asset("subscriptions.json"), System.currentTimeMillis(), false)
        val account = source.stats.limits.providers.first()
        val snapshot = source.copy(stats = source.stats.copy(
            periods = source.stats.periods + ("today" to source.today.copy(totalTokens = Long.MAX_VALUE)),
            limits = source.stats.limits.copy(providers = listOf(account, account.copy(provider = "claude"))),
        ))
        instrumentation.runOnMainSync {
            for (scale in listOf(1f, 1.3f)) {
                val configuration = android.content.res.Configuration(context.resources.configuration).apply { fontScale = scale }
                val sizedContext = context.createConfigurationContext(configuration)
                val density = sizedContext.resources.displayMetrics.density
                for (layout in WidgetLayout.entries) {
                    val view = UsageWidgetProvider.render(sizedContext, snapshot, InterfaceTheme.Default, layout).apply(sizedContext, FrameLayout(sizedContext))
                    val width = (layout.width * density).toInt()
                    val height = (layout.height * density * if (layout in listOf(WidgetLayout.Compact, WidgetLayout.Wide)) 1f else scale).toInt()
                    view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, width, height)
                    val time = view.findViewById<TextView>(R.id.widget_time)
                    if (time != null) assertTrue("$layout at $scale must keep its footer inside the widget: ${time.bottom} vs ${height - view.findViewById<View>(R.id.widget_root).paddingBottom}", time.bottom <= height - view.findViewById<View>(R.id.widget_root).paddingBottom)
                    for (id in listOf(R.id.widget_refresh, R.id.widget_live)) {
                        // The narrow layouts keep Refresh in a footer that only fits from 150 dp up.
                        if (id == R.id.widget_refresh && view.findViewById<View>(R.id.widget_footer)?.visibility == View.GONE) continue
                        val button = view.findViewById<View>(id)
                        val bounds = android.graphics.Rect()
                        button.getDrawingRect(bounds)
                        (view as android.view.ViewGroup).offsetDescendantRectToMyCoords(button, bounds)
                        assertTrue("$layout at $scale control $id must fit: $bounds in ${width}x$height with padding ${view.findViewById<View>(R.id.widget_root).paddingRight},${view.findViewById<View>(R.id.widget_root).paddingBottom}", bounds.bottom <= height - view.findViewById<View>(R.id.widget_root).paddingBottom && bounds.right <= width - view.findViewById<View>(R.id.widget_root).paddingRight)
                        assertTrue("$layout needs usable control targets", button.width >= 48 * density - 1 && button.height >= 48 * density - 1)
                        if (button is TextView) assertTrue("$layout control label must fit", button.paint.measureText(button.text.toString()) <= button.width)
                    }
                    val total = view.findViewById<TextView>(R.id.widget_tokens)
                    assertTrue("$layout at $scale: full digits ${total.paint.measureText(total.text.toString())} must fit ${total.width} at ${total.textSize}", total.paint.measureText(total.text.toString()) <= total.width)
                    run {
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        drawWidget(view, bitmap)
                        context.openFileOutput("widget-minimum-${layout.name.lowercase()}-$scale.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
            }
        }
    }

    @Test fun pickerAdvertisesSmallDefaultAndPopulatedPreview() {
        val info = android.appwidget.AppWidgetManager.getInstance(context).installedProviders.single {
            it.provider == android.content.ComponentName(context, UsageWidgetProvider::class.java)
        }
        assertEquals(2, info.targetCellWidth)
        assertEquals(2, info.targetCellHeight)
        val density = context.resources.displayMetrics.density
        assertEquals((110 * density).roundToInt(), info.minResizeWidth)
        assertEquals((110 * density).roundToInt(), info.minResizeHeight)
        assertEquals(R.layout.usage_widget_compact, info.initialLayout)
        assertEquals(R.layout.usage_widget_preview, info.previewLayout)
        instrumentation.runOnMainSync {
            val preview = android.widget.RemoteViews(context.packageName, info.previewLayout).apply(context, FrameLayout(context))
            val side = (160 * density).toInt()
            preview.measure(View.MeasureSpec.makeMeasureSpec(side, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(side, View.MeasureSpec.AT_MOST))
            preview.layout(0, 0, preview.measuredWidth, preview.measuredHeight)
            assertEquals(preview.width, preview.height)
            // Older launchers show the picture itself, so it has to be this widget's own.
            assertEquals(R.drawable.widget_sample_usage, info.previewImage)
            val picture = preview.findViewById<android.widget.ImageView>(R.id.widget_sample).drawable
            assertEquals(1f, picture.intrinsicWidth / picture.intrinsicHeight.toFloat(), 0.01f)
            val bitmap = Bitmap.createBitmap(preview.width, preview.height, Bitmap.Config.ARGB_8888)
            drawWidget(preview, bitmap)
            context.openFileOutput("widget-picker-preview.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun livePollsWithoutDashboardSwitchesToOneStreamThenStops() {
        check(context.packageName.endsWith(".preview"))
        grantFixtureNetworkAccess()
        val address = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }.hostAddress
        val streams = AtomicInteger()
        val opened = AtomicInteger()
        val statsReads = AtomicInteger()
        val requestedStreamV4 = AtomicBoolean()
        val server = ServerSocket(0)
        val serverThread = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    socket.use {
                        runCatching {
                            val reader = socket.getInputStream().bufferedReader()
                            val path = reader.readLine().split(' ')[1].substringBefore('?')
                            while (true) {
                                val header = reader.readLine() ?: break
                                if (header.isEmpty()) break
                                if (header.equals("x-token-monitor-stream: 4", ignoreCase = true)) requestedStreamV4.set(true)
                            }
                            val output = socket.getOutputStream()
                            if (path == "/api/stats/stream") {
                                streams.incrementAndGet(); opened.incrementAndGet()
                                try {
                                    output.write("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n\r\n".toByteArray()); output.flush()
                                    var total = 125430L
                                    while (true) {
                                        val raw = kotlinx.serialization.json.Json.parseToJsonElement(asset("stats.json").replace("125430", (++total).toString())).toString()
                                        output.write("event: snapshot\ndata: {\"stats\":$raw}\n\n".toByteArray()); output.flush()
                                        Thread.sleep(200)
                                    }
                                } finally { streams.decrementAndGet() }
                            } else {
                                if (path == "/api/stats") statsReads.incrementAndGet()
                                val body = asset(path.substringAfterLast('/') + ".json").toByteArray()
                                output.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray()); output.write(body); output.flush()
                            }
                        }
                    }
                }
            }
        }
        try {
            SecureConnectionStore(context).save(confirmedFixtureHub(context, "http://$address:${server.localPort}", "synthetic-test"))
            fun start(action: String) = WidgetLiveService.start(context, action)
            start(WidgetLiveService.ACTION_LIVE)
            await { WidgetRuntime.session.connected && WidgetRuntime.session.snapshot != null }
            if (android.os.Build.VERSION.SDK_INT >= 36 &&
                android.os.Build.VERSION.SDK_INT_FULL >= android.os.Build.VERSION_CODES_FULL.BAKLAVA_1) {
                val manager = context.getSystemService(android.app.NotificationManager::class.java)
                await { manager.activeNotifications.any { it.id == 71 } }
                val notification = manager.activeNotifications.single { it.id == 71 }.notification
                assertTrue("The manifest permits Live promotion", manager.canPostPromotedNotifications())
                assertTrue("The Live notification meets platform promotion requirements", notification.hasPromotableCharacteristics())
                assertTrue("The emulator posts a promoted Live notification", notification.flags and android.app.Notification.FLAG_PROMOTED_ONGOING != 0)
            }
            if (InstrumentationRegistry.getArguments().getString("capture_live") != null) captureLive()
            assertTrue(WidgetRuntime.session.enabled)
            assertEquals("Widget Live should not open SSE while the dashboard is closed", 0, opened.get())
            assertEquals("The initial snapshot should read stats once", 1, statsReads.get())
            Thread.sleep(1_000)
            assertEquals("Widget Live must not poll aggressively", 1, statsReads.get())
            lateinit var hub: io.github.theminionooo.tokenmonitor.data.HubRepository
            val dashboardOwner = Any()
            instrumentation.runOnMainSync {
                hub = HubRepositoryPool.acquire(context)
                hub.setDashboardVisible(dashboardOwner, true)
            }
            await { opened.get() == 1 && streams.get() == 1 }
            assertTrue("Dashboard streams must negotiate protocol v4", requestedStreamV4.get())
            instrumentation.runOnMainSync {
                hub.setDashboardVisible(dashboardOwner, false)
                HubRepositoryPool.release(hub)
            }
            await { streams.get() == 0 && WidgetRuntime.session.connected }
            assertEquals("Opening the dashboard should create exactly one SSE stream", 1, opened.get())
            instrumentation.runOnMainSync { WidgetLiveService.stop(context) }
            await { !WidgetRuntime.session.enabled && streams.get() == 0 }
            val readsBeforeRefresh = statsReads.get()
            start(WidgetLiveService.ACTION_REFRESH)
            await { WidgetRuntime.session.snapshot?.fromCache == false }
            await { !WidgetRuntime.session.enabled && !WidgetRuntime.session.refreshing && streams.get() == 0 }
            assertTrue("Manual refresh should perform another stats read", statsReads.get() > readsBeforeRefresh)
        } finally {
            instrumentation.runOnMainSync { WidgetLiveService.stop(context) }
            SecureConnectionStore(context).clear()
            SnapshotCache(context).clear()
            server.close()
            serverThread.join(1000)
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(30)
        assertTrue("Widget condition did not become true within ten seconds", condition())
    }

    private fun captureLive() {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        await { manager.activeNotifications.any { it.id == 71 } }
        val notification = manager.activeNotifications.single { it.id == 71 }.notification
        if (android.os.Build.VERSION.SDK_INT >= 36) {
            android.util.Log.i("LivePromotionCheck",
                "canPost=${manager.canPostPromotedNotifications()} characteristics=${notification.hasPromotableCharacteristics()} " +
                    "promoted=${notification.flags and android.app.Notification.FLAG_PROMOTED_ONGOING != 0}")
        }
        val automation = instrumentation.uiAutomation
        automation.executeShellCommand("cmd statusbar expand-notifications").close()
        Thread.sleep(1200)
        val bitmap = checkNotNull(automation.takeScreenshot())
        context.openFileOutput("live-notification.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        automation.executeShellCommand("cmd statusbar collapse").close()
    }
}
