package io.github.theminionooo.tokenmonitor

import android.content.res.Configuration
import android.graphics.Rect
import android.text.format.DateFormat
import android.util.SizeF
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.ConnectionFormState
import io.github.theminionooo.tokenmonitor.ui.DashboardDestination
import io.github.theminionooo.tokenmonitor.ui.DashboardScaffold
import io.github.theminionooo.tokenmonitor.ui.HubDiscoveryState
import io.github.theminionooo.tokenmonitor.ui.AppLanguage
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.ServiceStatusState
import io.github.theminionooo.tokenmonitor.ui.widgetTimestampFormat
import io.github.theminionooo.tokenmonitor.widget.UsageWidgetProvider
import io.github.theminionooo.tokenmonitor.widget.WidgetLayout
import io.github.theminionooo.tokenmonitor.widget.WidgetSession
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DashboardGapsTest {
    @get:Rule val compose = createComposeRule()

    private val url = "http://192.168.1.50:17321"
    private var confirmations = 0
    private val state = mutableStateOf(HubRepositoryState())
    private val form = mutableStateOf(ConnectionFormState())

    private fun mount(initial: HubRepositoryState, destination: DashboardDestination, options: DisplayOptions = DisplayOptions()) {
        state.value = initial
        compose.setContent {
            DashboardScaffold(state = state.value, destination = destination, form = form.value, displayOptions = options,
                serviceStatus = ServiceStatusState(), onChoose = {}, onRefresh = {}, onSaveConnection = { _, _, _, _, _ -> },
                displayActions = noDisplaySettingsActions, onDisconnect = {}, onOpenServicePage = {}, onOpenReleasePage = {},
                discovery = HubDiscoveryState(), onFindHomeHub = {}, onConfirmHomeNetwork = { confirmations++ })
        }
    }

    @Test fun homeNetworkApprovalIsAskedForInsteadOfReportedAsAnError() {
        mount(HubRepositoryState(hasConnection = true, connectionUrl = url, allowLocalNetwork = true,
            homeNetworkApprovalRequired = true, message = "Confirm this home network in Settings."), DashboardDestination.Home)
        compose.runOnIdle { form.value = ConnectionFormState(result = "An earlier Settings change failed.") }
        compose.onNodeWithText("Is this your home network?").assertIsDisplayed()
        compose.onAllNodesWithText("Can't reach your Hub").assertCountEquals(0)
        compose.onAllNodesWithText("Try again").assertCountEquals(0)

        compose.runOnIdle { state.value = state.value.copy(snapshot = HubSnapshot()) }
        compose.onNodeWithText("New home network. Showing saved data.").assertIsDisplayed()
        compose.onAllNodesWithText("An earlier Settings change failed.", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Confirm").performClick()
        compose.runOnIdle { assertEquals(1, confirmations) }

        compose.runOnIdle { form.value = ConnectionFormState(result = "Connect to your home network and try again.") }
        compose.onNodeWithText("Connect to your home network and try again.").assertIsDisplayed()
    }

    @Test fun rangesWithoutSessionsOfferPeriodsThatHaveThem() {
        mount(HubRepositoryState(hasConnection = true, connectionUrl = url, snapshot = HubSnapshot(), streamActive = true),
            DashboardDestination.Sessions, DisplayOptions(defaultPeriod = "Yesterday"))
        compose.onAllNodesWithText("Search title, ID, tool, model, or project").assertCountEquals(0)
        compose.onNodeWithText("Show today").performClick()
        compose.onNodeWithText("No sessions yet today.").assertIsDisplayed()
        compose.onAllNodesWithText("Show today").assertCountEquals(0)
    }

    @Test fun everyWidgetWidthSaysWhenItsReadingWasTaken() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = System.currentTimeMillis()
        val snapshot = HubSnapshot(capturedAt = now)
        val time = widgetTimestampFormat(AppLanguage.locale(), ZoneId.systemDefault(), DateFormat.is24HourFormat(context), dateSkeleton = null)
            .format(Instant.ofEpochMilli(now))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (session in listOf(WidgetSession(enabled = true, connected = true, expiresAt = now + 3_600_000), WidgetSession(), WidgetSession(connectionFailed = true)))
                for ((layout, width) in listOf(WidgetLayout.Overview to 260, WidgetLayout.Large to 260, WidgetLayout.Overview to 360, WidgetLayout.Wide to 260)) {
                    val view = UsageWidgetProvider.render(context, snapshot, InterfaceTheme.Default, layout, session = session,
                        size = SizeF(width.toFloat(), layout.height.toFloat()), now = now).apply(context, FrameLayout(context))
                    val shown = view.findViewById<TextView>(R.id.widget_cost).text.toString()
                    assertTrue("$layout at $width dp shows \"$shown\"", shown.endsWith(time))
                }
        }
    }

    @Test fun widgetStatsLeaveRoomForKoreanChineseAndJapaneseUnits() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val captions = "오늘 활동 중 今天活跃 今日アクティブ"
        val cut = mutableListOf<String>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (dpi in listOf(160, 240, 320, 420, 480, 560)) {
                val context = target.createConfigurationContext(Configuration(target.resources.configuration).apply { densityDpi = dpi; fontScale = 1f })
                for (value in listOf("3시간 31분", "3小时31分", "3時間31分", "65 日", "65 days")) {
                    val root = LayoutInflater.from(context).inflate(R.layout.widget_stats, FrameLayout(context), false)
                    val views = listOf(R.id.widget_stat_2_value to value, R.id.widget_stat_2_label to captions)
                        .map { (id, shown) -> root.findViewById<TextView>(id).also { it.text = shown } }
                    root.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
                    root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                    for (view in views) {
                        val shown = view.text.toString()
                        val ink = Rect().also { view.paint.getTextBounds(shown, 0, shown.length, it) }
                        val top = view.baseline + ink.top
                        val below = view.height - view.baseline - ink.bottom
                        if (top < 0 || below < 0) cut += "$shown at $dpi dpi: top $top, bottom $below"
                    }
                }
            }
        }
        assertEquals(emptyList<String>(), cut.distinct())
    }
}
