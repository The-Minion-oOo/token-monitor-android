package io.github.theminionooo.tokenmonitor

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.ConnectionFormState
import io.github.theminionooo.tokenmonitor.ui.DashboardDestination
import io.github.theminionooo.tokenmonitor.ui.DashboardScaffold
import io.github.theminionooo.tokenmonitor.ui.HubDiscoveryState
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.ServiceStatusState
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FixedRangeDetailsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun toolModelsStayVisibleBetweenAnUploadAndItsRangePublication() {
        val today = LocalDate.of(2026, 3, 11)
        val yesterday = today.minusDays(1)
        fun at(hour: Long) = today.atStartOfDay(ZoneId.systemDefault()).plusHours(hour).toInstant()
        val history = HubHistory(daily = listOf(HistoryPoint(yesterday.toString(), 80, 1.0,
            perClient = mapOf("codex" to HistoryAttribution(80, 1.0)),
            perModel = mapOf("past-model" to HistoryAttribution(80, 1.0)))))
        fun snapshot(hour: Long, revisions: String) = HubSnapshot(
            stats = HubProtocolParser.decodeStats(
                """{"fixedRangeRevisions":{$revisions},"devices":[{"deviceId":"desk","updatedAt":"${at(hour)}"}]}""",
            ).let { stats -> stats.copy(devices = stats.devices.map { it.copy(history = history) }) },
            history = history,
        )
        var snapshot by mutableStateOf(snapshot(12, "\"desk\":\"r1\""))
        var destination by mutableStateOf(DashboardDestination.Tools)
        var reads = 0
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalInteractionMotion provides false, LocalNow provides at(15).toEpochMilli()) {
                    DashboardScaffold(
                        state = HubRepositoryState(snapshot = snapshot, streamActive = true),
                        destination = destination,
                        form = ConnectionFormState(),
                        displayOptions = DisplayOptions(defaultPeriod = "Yesterday"),
                        serviceStatus = ServiceStatusState(),
                        onChoose = { destination = it }, onRefresh = {}, onSaveConnection = { _, _, _, _, _ -> },
                        displayActions = noDisplaySettingsActions, onDisconnect = {},
                        onOpenServicePage = {}, onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {},
                        readFixedRanges = { publications ->
                            reads++
                            publications.associateWith { publication ->
                                HubProtocolParser.decodeFixedRangeIndex(
                                    """
                                    {"revision":"${publication.revision}","observedAt":"${publication.observedAt}","ranges":{
                                      "$yesterday":{"start":"$yesterday","end":"$yesterday","totals":{"totalTokens":80,
                                        "clients":{"codex":80},"models":{"past-model":80},"clientModels":{"codex":{"past-model":80}}}},
                                      "$today":{"start":"$today","end":"$today","totals":{"totalTokens":0}}
                                    }}
                                    """.trimIndent(),
                                    publication,
                                )
                            }
                        },
                    )
                }
            }
        }

        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("past-model").assertIsDisplayed()

        compose.runOnIdle { snapshot = snapshot(13, "") }
        compose.onNodeWithText("past-model").assertIsDisplayed()

        compose.runOnIdle { snapshot = snapshot(13, "\"desk\":\"r2\"") }
        compose.onNodeWithText("past-model").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, reads) }
    }
}
