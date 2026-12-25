package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.opengl.GLSurfaceView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.domain.ModelNames
import io.github.theminionooo.tokenmonitor.domain.buildRecap
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.recap.Move
import io.github.theminionooo.tokenmonitor.ui.recap.RecapInvite
import io.github.theminionooo.tokenmonitor.ui.recap.RecapScenes
import io.github.theminionooo.tokenmonitor.ui.recap.RecapScreen
import io.github.theminionooo.tokenmonitor.ui.recap.RecapStage
import io.github.theminionooo.tokenmonitor.ui.recap.Shape
import io.github.theminionooo.tokenmonitor.ui.recap.canDrawScenes
import io.github.theminionooo.tokenmonitor.ui.recap.recapLibrary
import io.github.theminionooo.tokenmonitor.ui.recap.rememberRecapOffer
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecapInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val library = recapLibrary(RecapFixture.snapshot, ModelNames(), RecapFixture.end)

    private fun show(content: @Composable () -> Unit) = compose.setContent { Themed(content) }

    @Composable private fun Themed(content: @Composable () -> Unit) {
        val palette = Palette.from(InterfaceTheme.Default)
        MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false,
                LocalNow provides RecapFixture.end.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), content = content)
        }
    }

    private fun waitFor(text: String) = compose.waitUntil("\"$text\" is shown", 20_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun next(text: String) { compose.onNodeWithContentDescription("Next").performClick(); waitFor(text) }

    @Test fun everyChapterCanBeReadAndGuessedWithoutMotion() {
        var closed = 0
        show { RecapScreen(library, library.ranges.first { it.id == "2026" }) { closed++ } }
        waitFor("Your 2026, in 36,000 sparks")
        compose.onNodeWithText("Begin").performClick()
        waitFor("tokens")
        next("You built")
        next("Which tool did the most work?")
        compose.onNodeWithText("Cursor").performClick()
        waitFor("It was Codex")
        next("took the lead")
        next("Your favorite changed")
        next("Which weekday was your busiest?")
        next("Tuesday")
        next("usual days")
        next("32 days without a break")
        next("hours")
        next("Your plans returned")
        next("The Marathoner")
        next("My 2026 with AI")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("The Marathoner")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.runOnIdle { assertEquals(1, closed) }
    }

    @Test fun anotherPeriodCanBeChosenAndRotationKeepsThePlace() {
        val rotation = StateRestorationTester(compose)
        rotation.setContent { Themed { RecapScreen(library, library.ranges.first { it.id == "2026" }) { } } }
        waitFor("Choose a year or month")
        compose.onNodeWithText("Choose a year or month").performClick()
        waitFor("December 2026")
        compose.onNodeWithText("December 2026").performClick()
        waitFor("Your December, in 36,000 sparks")
        compose.onNodeWithText("Begin").performClick()
        waitFor("tokens")
        next("You built")
        rotation.emulateSavedInstanceStateRestore()
        waitFor("You built")
    }

    @Test fun theSharedPictureHidesCostUntilAskedAndCanHideNames() {
        show { RecapScreen(library, library.ranges.first { it.id == "2026" }) { } }
        waitFor("Begin")
        repeat(14) { compose.onNodeWithContentDescription("Next").performClick(); compose.waitForIdle() }
        waitFor("My 2026 with AI")
        compose.onNodeWithText("Cost").assertIsNotSelected()
        compose.onNodeWithText("API value").assertDoesNotExist()
        compose.onNodeWithText("Codex").assertIsDisplayed()
        compose.onNodeWithText("Names").performClick().assertIsNotSelected()
        compose.onNodeWithText("Codex").assertDoesNotExist()
        compose.onNodeWithText("Cost").performClick().assertIsSelected()
        compose.onNodeWithText("API value").assertIsDisplayed()
    }

    @Test fun homeOffersTheRecapUntilItIsDismissed() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("recap", Context.MODE_PRIVATE)
        val before = store.getString("dismissed", null)
        store.edit().remove("dismissed").commit()
        try {
            val opened = mutableListOf<String>()
            show { Column { rememberRecapOffer(RecapFixture.snapshot, ModelNames())?.let { RecapInvite(it, opened::add) } } }
            waitFor("Your 2026 recap is ready")
            compose.onNodeWithText("Watch").performClick()
            compose.runOnIdle { assertEquals(listOf("2026"), opened) }
            compose.onNodeWithText("Not now").performClick()
            compose.onNodeWithText("Your 2026 recap is ready").assertDoesNotExist()
            assertEquals("2026", store.getString("dismissed", null))
        } finally {
            store.edit().putString("dismissed", before).commit()
        }
    }

    /** The shaders are compiled by the phone, so a mistake in them only shows when something is drawn. */
    @Test fun theScenesDrawOnThisDevice() {
        // Without the right graphics the app shows only the figures, which the other tests cover.
        if (!canDrawScenes()) return
        val colors = List(5) { floatArrayOf(.4f, .7f, .8f) }
        val data = buildRecap(library.days, library.ranges.first { it.id == "2026" })!!
        val stage = RecapStage(RecapScenes(data, colors, colors, shortArrayOf(20, 20, 200, 300)), still = true)
        stage.form(Shape.City, Move())
        stage.city = true
        compose.setContent {
            AndroidView({ GLSurfaceView(it).apply { setEGLContextClientVersion(3); setEGLConfigChooser(8, 8, 8, 0, 16, 0); setRenderer(stage) } }, Modifier.fillMaxSize())
        }
        compose.waitUntil(20_000) { stage.view != null || stage.failed }
        assertFalse(stage.failed)
        assertTrue(stage.view!!.project(0f, 0f, -20f, FloatArray(3)).all { it.isFinite() })
    }
}
