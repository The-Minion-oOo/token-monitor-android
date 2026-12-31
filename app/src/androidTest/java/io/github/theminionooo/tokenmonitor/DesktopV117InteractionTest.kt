package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.domain.LeaderboardParser
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardRow
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.domain.ModelNames
import io.github.theminionooo.tokenmonitor.domain.SystemHistory
import io.github.theminionooo.tokenmonitor.domain.SystemReading
import io.github.theminionooo.tokenmonitor.domain.buildRecap
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardActions
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardReplayState
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardScreen
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardState
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LocalLeaderboardPictures
import io.github.theminionooo.tokenmonitor.ui.recap.FilmShape
import io.github.theminionooo.tokenmonitor.ui.recap.RecapFilm
import io.github.theminionooo.tokenmonitor.ui.recap.RecapScenes
import io.github.theminionooo.tokenmonitor.ui.recap.RecapScreen
import io.github.theminionooo.tokenmonitor.ui.recap.RecapStage
import io.github.theminionooo.tokenmonitor.ui.recap.canDrawScenes
import io.github.theminionooo.tokenmonitor.ui.recap.recapLibrary
import io.github.theminionooo.tokenmonitor.ui.system.LocalSystem
import io.github.theminionooo.tokenmonitor.ui.system.LocalSystemActions
import io.github.theminionooo.tokenmonitor.ui.system.SystemActions
import io.github.theminionooo.tokenmonitor.ui.system.SystemPanel
import io.github.theminionooo.tokenmonitor.ui.system.SystemProblem
import io.github.theminionooo.tokenmonitor.ui.system.SystemState
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DesktopV117InteractionTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun show(motion: Boolean = false, content: @Composable () -> Unit) = compose.setContent {
        val palette = Palette.from(InterfaceTheme.Light)
        MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
            // No picture is fetched in a test.
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides motion, LocalNow provides System.currentTimeMillis(), LocalLeaderboardPictures provides false, content = content)
        }
    }

    private fun snapshot() = Instant.now().let { at ->
        val devices = listOf("desk" to "Workstation", "laptop" to "Travel laptop", "quiet" to "Old server").joinToString(",") { (id, name) -> """{"deviceId":"$id","hostname":"$name","updatedAt":"$at","periods":{"today":{"totalTokens":1}}}""" }
        HubProtocolParser.decodeSnapshot("""{"ok":true,"role":"hub"}""", """{"updatedAt":"$at","periods":{"today":{"totalTokens":3}},"devices":[$devices]}""", null, null, null, at.toEpochMilli())
    }

    @Test fun systemStatusExplainsItselfThenShowsEachComputer() {
        val snapshot = snapshot()
        val now = System.currentTimeMillis()
        val gib = 1024.0 * 1024 * 1024
        fun readings(id: String, cpu: Double, gpu: Double?) = List(4) { SystemReading(id, now - (3 - it) * 10_000, cpu, gpu, 8 * gib, 16 * gib, 1_400_000.0, 20_000.0) }
        var state by mutableStateOf(SystemState(loaded = true, problem = SystemProblem.NeedsSecret))
        var paused: Boolean? = null
        show {
            CompositionLocalProvider(LocalSystem provides state, LocalSystemActions provides SystemActions(pause = { paused = it })) {
                Column(Modifier.verticalScroll(rememberScrollState())) { SystemPanel(snapshot, active = true, source = "test") }
            }
        }
        compose.onNodeWithText("only when it has a secret", substring = true).assertIsDisplayed()
        compose.onNodeWithText("turn on Share totals with Hub", substring = true).assertExists()
        state = SystemState(loaded = true, sharing = setOf("desk", "laptop"), history = SystemHistory(mapOf("desk" to readings("desk", 20.0, 30.0), "laptop" to readings("laptop", 90.0, null))))
        compose.onNodeWithText("Computers sharing: 2").assertIsDisplayed()
        fun top(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().positionInRoot.y
        assertTrue("By name at first", top("Travel laptop") < top("Workstation"))
        compose.onNodeWithText("Sort: Name").performClick()
        compose.onAllNodesWithText("GPU").let { rows -> rows[rows.fetchSemanticsNodes().lastIndex].performClick() }
        compose.waitForIdle()
        assertTrue("A computer without the reading goes last", top("Workstation") < top("Travel laptop"))
        compose.onNodeWithText("90%").performScrollTo().performClick()
        compose.onNodeWithContentDescription("CPU over the last 5 minutes. Average 90%, highest 90%.").assertExists()
        compose.onNodeWithText("Not sharing: Old server", substring = true).assertExists()
        compose.onNodeWithText("Pause").performScrollTo().performClick()
        assertEquals(true, paused)
    }

    @Test fun systemStatusWaitsUntilItIsTurnedOn() {
        val name = "system-options-${System.nanoTime()}"
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(original: String?, mode: Int) = baseContext.getSharedPreferences(name, mode)
            override fun getApplicationContext(): Context = this
        }
        try {
            val saved = isolated.getSharedPreferences(name, Context.MODE_PRIVATE)
            saved.edit().putString("visible_views", "Home,Limits").commit()
            val options = DisplayPreferences(isolated)
            assertFalse("Desktop starts with it off too", "System status" in options.options.value.visibleViews)
            options.setViewVisible("System status", true)
            assertTrue("System status" in DisplayPreferences(isolated).options.value.visibleViews)
        } finally {
            // Waits for the last write, which would otherwise bring the file back.
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun rankTrendsStopAtTheChosenDay() {
        val people = (1..3).map { LeaderboardPerson(it.toLong(), "sample-$it", "Person $it") }
        val history = LeaderboardParser.replay("""{"rows":[
            {"id":1,"login":"sample-1","name":"Person 1","history":[["2026-12-01",3,100,1],["2026-12-02",1,9000000,2]]},
            {"id":2,"login":"sample-2","name":"Person 2","history":[["2026-12-01",1,5000000,1],["2026-12-02",2,6000000,2]]},
            {"id":3,"login":"sample-3","name":"Person 3","history":[["2026-12-02",40,2000000,2]]}]}""")
        val list = LeaderboardState(allowed = true, loaded = true, period = LeaderboardPeriod.All, people = 50, rows = people.mapIndexed { i, person -> LeaderboardRow(person, i + 1, 100L - i, 1.0) })
        var state by mutableStateOf(list)
        show {
            LeaderboardScreen(state, LeaderboardActions(
                openReplay = { state = list.copy(replay = LeaderboardReplayState(LeaderboardPeriod.All, LeaderboardSort.Tokens, listOf(1, 2, 3), mapOf(LeaderboardSort.Tokens to history))) },
                sortReplay = { state = state.copy(replay = state.replay!!.copy(sort = it)) }, closeReplay = { state = list },
            ))
        }
        compose.onNodeWithText("Rank trends").performClick()
        // Without motion it opens on the newest day.
        compose.onNodeWithText("40").assertIsDisplayed()
        compose.onNodeWithText("9.0M").assertIsDisplayed()
        compose.onNodeWithContentDescription("Rank trends").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.onAllNodesWithText("Person 3").assertCountEquals(0)
        compose.onNodeWithText("5.0M").assertIsDisplayed()
        compose.onNodeWithText("Cost").performClick()
        compose.onNodeWithText("Loading the ranking…").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to the leaderboard").performClick()
        compose.onNodeWithText("Everyone").assertIsDisplayed()
    }

    /** People join and leave while it plays, which composes and drops rows halfway through. */
    @Test fun rankTrendsPlayToTheEndWhilePeopleComeAndGo() {
        val rows = (1..50).joinToString(",") { id ->
            val days = (1..14).filter { day -> id == 1 || (day + id) % 14 > id % 6 }.joinToString(",") { day -> """["2026-12-%02d",%d,%d,1]""".format(day, 1 + (id * 7 + day * id) % 50, id * day * 1000L) }
            """{"id":$id,"login":"sample-$id","name":"Person $id","history":[$days]}"""
        }
        val replay = LeaderboardReplayState(LeaderboardPeriod.All, LeaderboardSort.Tokens, (1L..50L).toList(), mapOf(LeaderboardSort.Tokens to LeaderboardParser.replay("""{"rows":[$rows]}""")))
        compose.mainClock.autoAdvance = false
        show(motion = true) { LeaderboardScreen(LeaderboardState(allowed = true, loaded = true, replay = replay), LeaderboardActions()) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        repeat(110) { compose.mainClock.advanceTimeBy(50) }
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        compose.onNodeWithText("12/14").assertIsDisplayed()
    }

    @Test fun aVideoHoldsBothTheSceneAndTheWords() {
        // A phone that can't draw the scenes doesn't offer a video.
        if (!canDrawScenes()) return
        val library = recapLibrary(RecapFixture.snapshot, ModelNames(), RecapFixture.end)
        val colors = List(5) { floatArrayOf(.4f, .7f, .8f) }
        val data = buildRecap(library.days, library.ranges.first { it.id == "2026" })!!
        val stage = RecapStage(RecapScenes(data, colors, colors, shortArrayOf(20, 20, 200, 300)), still = false)
        stage.glow = arrayOf(floatArrayOf(0f, .6f, 0f), floatArrayOf(0f, .6f, 0f))
        val file = File.createTempFile("film", ".mp4", context.cacheDir)
        val film = RecapFilm(stage, FilmShape.Square, file)
        lateinit var words: GraphicsLayer
        compose.setContent {
            words = rememberGraphicsLayer()
            Box(Modifier.size(10.dp).drawWithContent { words.record(size = film.size) { drawRect(Color.Red, size = Size(size.width, size.height / 4)) } })
        }
        compose.waitForIdle()
        try {
            runBlocking {
                try {
                    film.open()
                    repeat(20) {
                        film.scene(.1f)
                        withContext(Dispatchers.Main) { film.frame(words) }
                    }
                    film.finish()
                } finally {
                    film.close()
                }
            }
            val reader = MediaMetadataRetriever()
            reader.setDataSource(file.path)
            assertTrue(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toInt() in 600..700)
            val picture = reader.getFrameAtTime(500_000, MediaMetadataRetriever.OPTION_CLOSEST)!!
            val word = picture.getPixel(picture.width / 2, picture.height / 20)
            val scene = picture.getPixel(picture.width / 2, picture.height * 19 / 20)
            assertTrue("The words belong at the top", AndroidColor.red(word) > 180 && AndroidColor.green(word) < 70)
            assertTrue("The scene shows where there are none", AndroidColor.green(scene) > 90 && AndroidColor.red(scene) < 70)
            reader.release()
        } finally {
            file.delete()
        }
    }

    @Test fun theVideoPageOffersShapesAndKeepsCostsBackUntilAsked() {
        if (!canDrawScenes()) return
        val library = recapLibrary(RecapFixture.snapshot, ModelNames(), RecapFixture.end)
        show { Box(Modifier.fillMaxSize()) { RecapScreen(library, library.ranges.first { it.id == "2026" }) { } } }
        fun waitFor(text: String) = compose.waitUntil("\"$text\" is shown", 20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        waitFor("Begin")
        repeat(14) { compose.onNodeWithContentDescription("Next").performClick(); compose.waitForIdle() }
        waitFor("Make a video")
        compose.onNodeWithText("Make a video").performClick()
        waitFor("Recap video")
        compose.onNodeWithText("Portrait").assertExists()
        compose.onNodeWithText("Wide").performClick()
        // One Names button: the page behind can't be reached.
        compose.onNodeWithText("Names").performClick().assertIsNotSelected()
        compose.onNodeWithText("Cost").assertIsNotSelected()
        compose.onNodeWithText("goes nowhere until you share it", substring = true).assertExists()
    }
}
