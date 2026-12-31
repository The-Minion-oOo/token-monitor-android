package io.github.theminionooo.tokenmonitor

import android.graphics.Bitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.GeneralClickAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Tap
import androidx.test.espresso.matcher.RootMatchers.isDialog as isDialogWindow
import android.view.WindowManager
import androidx.test.espresso.matcher.ViewMatchers.isRoot as isRootView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Production screens, synthetic state only; never reads a pairing or contacts a Hub. */
class InternetHubUiTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var savedConsent: Boolean? = null

    private var disabledCalls = 0
    private var savedPairing by mutableStateOf(HubRepositoryState())
    private var connectionForm by mutableStateOf(ConnectionFormState())
    private val dialogTitle = "Turn off internet access?"

    private fun screen(state: HubRepositoryState, theme: InterfaceTheme = InterfaceTheme.Default, profileActions: HubProfileActions? = null) {
        savedPairing = state
        check(context.packageName.endsWith(".preview"))
        val palette = Palette.from(theme)
        compose.setContent {
            MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
                CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                    Box(Modifier.size(393.dp, 820.dp).background(palette.shell).testTag("https-screen")) {
                        DashboardScaffold(state = savedPairing, destination = DashboardDestination.Settings,
                            form = connectionForm, displayOptions = DisplayOptions(), serviceStatus = ServiceStatusState(),
                            onChoose = {}, onRefresh = {}, onSaveConnection = { _, _, _, _, internet -> savedConsent = internet },
                            displayActions = noDisplaySettingsActions,
                            profileActions = profileActions,
                            onDisablePublicHttps = {
                                disabledCalls++
                                savedPairing = savedPairing.copy(allowPublicHttps = false)
                            },
                            onDisconnect = {}, onOpenServicePage = {}, onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {})
                    }
                }
            }
        }
    }

    @Test fun recoveryRequiresConfirmationAndOffersRetry() {
        var retries = 0
        var resets = 0
        screen(HubRepositoryState(savedHubsUnreadable = true, savedHubsResetAvailable = true), profileActions = HubProfileActions(
            add = { _, _, _, _, _, _ -> }, pairQr = { _, _ -> },
            select = {},
            rename = { _, _ -> },
            remove = {},
            retryRead = { retries++ },
            resetUnreadable = { resets++ },
        ))
        compose.onNodeWithText("Android couldn't read your saved Hubs.").assertIsDisplayed()
        compose.onNodeWithText("PAIR WITH YOUR DESKTOP").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.onNodeWithText("Reset saved Hubs").performClick()
        compose.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(0, resets) }
        compose.onNodeWithText("Reset saved Hubs").performClick()
        compose.onNode(isDialog()).assertExists()
        compose.onAllNodes(hasText("Reset saved Hubs") and hasClickAction()).onLast().performClick()
        compose.runOnIdle { assertEquals(1, resets) }
    }

    @Test fun temporaryRecoveryShowsRetryFeedbackAndHidesReset() {
        val message = "Android still couldn't read your saved Hubs. Try again after restarting the app."
        screen(HubRepositoryState(savedHubsUnreadable = true), profileActions = HubProfileActions(
            add = { _, _, _, _, _, _ -> }, pairQr = { _, _ -> }, select = {}, rename = { _, _ -> }, remove = {},
            retryRead = { connectionForm = ConnectionFormState(result = message, profileUpdateFailed = true) },
            resetUnreadable = { error("A temporary read failure must not offer reset") },
        ))
        compose.onNodeWithText("Reset saved Hubs").assertDoesNotExist()
        compose.onNodeWithText(message).assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText(message).assertIsDisplayed()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onNodeWithTag("https-screen").captureToImage().asAndroidBitmap()
        context.openFileOutput("https-$name.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pairingStartsOffAndExplainsTheSecretWhenEnabled() {
        screen(HubRepositoryState())
        capture("pairing-intro")
        val toggle = compose.onNodeWithContentDescription("Allow an internet Hub over HTTPS")
        toggle.performScrollTo().assertIsOff()
        compose.onNodeWithText("CONNECT", useUnmergedTree = true).performScrollTo()
        capture("pairing-off")
        toggle.performClick().assertIsOn()
        compose.onNodeWithText("The Hub secret can also change data on the Hub.", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("CONNECT", useUnmergedTree = true).performScrollTo()
        capture("pairing-on")
        toggle.performScrollTo().performClick().assertIsOff()
        compose.onNodeWithText(dialogTitle).assertDoesNotExist()
        assertEquals(0, disabledCalls)
        toggle.performClick().assertIsOn()
        compose.onNodeWithText("CONNECT", useUnmergedTree = true).performScrollTo().performClick()
        assertEquals(true, savedConsent)
    }

    @Test fun savedInternetConsentAppearsInConnectionSettings() {
        screen(HubRepositoryState(hasConnection = true, connectionUrl = "https://hub.example.com", allowPublicHttps = true))
        val connection = compose.onNode(hasText("CONNECTION") and hasText("Internet (HTTPS)"))
        connection.assertIsDisplayed().assertHasClickAction()
        capture("settings-cards")
        connection.performClick().assertIsDisplayed()
        compose.onNodeWithContentDescription("Allow an internet Hub over HTTPS").performScrollTo().assertIsOn()
        compose.onNodeWithText("The Hub secret can also change data on the Hub.", substring = true).performScrollTo()
        compose.onNodeWithText("CHECK AND SAVE CONNECTION", useUnmergedTree = true).performScrollTo()
        capture("settings-on")
    }

    private fun internetPairing() = HubRepositoryState(
        hasConnection = true, connectionUrl = "https://hub.example.com", allowPublicHttps = true,
    )

    private fun toggle() = compose.onNodeWithContentDescription("Allow an internet Hub over HTTPS")

    private fun openConnection() {
        compose.onNodeWithText("CONNECTION", useUnmergedTree = true).performClick()
        toggle().performScrollTo().assertIsOn()
    }

    private fun captureDialog(name: String) {
        waitForDialogFocus()
        val bitmap = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
        context.openFileOutput("https-dialog-$name.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun keyboardShowing(inDialog: Boolean = true): Boolean {
        var showing = false
        onView(isRootView()).let { if (inDialog) it.inRoot(isDialogWindow()) else it }.check { view, error ->
            if (error != null) throw error
            showing = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) != false
        }
        return showing
    }

    private fun waitForDialogFocus() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Cancel") and isFocused()).fetchSemanticsNodes().isNotEmpty() && !keyboardShowing()
        }
        // Android can still move focus or bring the keyboard back while the window settles; neither may stick.
        repeat(5) {
            android.os.SystemClock.sleep(100)
            compose.waitForIdle()
            compose.onNodeWithText("Cancel").assertIsFocused()
            assertFalse("The keyboard is showing over the dialog", keyboardShowing())
        }
        onView(isRootView()).inRoot(isDialogWindow()).check { view, error ->
            if (error != null) throw error
            val mode = (view.layoutParams as WindowManager.LayoutParams).softInputMode
            assertEquals(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN, mode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE)
        }
    }

    private fun assertPairingUnchanged(initial: HubRepositoryState) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(dialogTitle).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(dialogTitle).assertDoesNotExist()
        toggle().assertIsOn()
        compose.runOnIdle {
            assertEquals(initial, savedPairing)
            assertEquals(0, disabledCalls)
        }
    }

    @Test fun savedInternetPairingRequiresConfirmationAndCancelIsTheDefault() {
        val initial = internetPairing()
        screen(initial)
        openConnection()
        // The saved route, rather than an unsaved edit, decides whether access is lost.
        compose.onNodeWithText(initial.connectionUrl!!).performScrollTo().performTextReplacement("100.88.1.2")
        toggle().performScrollTo().performClick()
        compose.onNodeWithText(dialogTitle).assertIsDisplayed()
        waitForDialogFocus()
        compose.onNodeWithText("Cancel").assertIsFocused()
        compose.onNodeWithText("This phone will stop connecting to your internet Hub. To turn it back on, you'll need to enter the Hub secret again.").assertIsDisplayed()
        compose.runOnIdle { assertEquals(initial, savedPairing); assertEquals(0, disabledCalls) }
        captureDialog("dark")
        compose.onNodeWithText("Cancel").performClick()
        assertPairingUnchanged(initial)
        toggle().performClick()
        compose.onNodeWithText("Turn off").performClick()
        compose.onNodeWithText(dialogTitle).assertDoesNotExist()
        toggle().assertIsOff()
        compose.runOnIdle {
            assertEquals(1, disabledCalls)
            assertEquals(initial.copy(allowPublicHttps = false), savedPairing)
        }
    }

    @Test fun backDismissesTheLightDialogWithoutChangingPairing() {
        val initial = internetPairing()
        screen(initial, InterfaceTheme.Porcelain)
        openConnection()
        compose.onNodeWithText(initial.connectionUrl!!).performScrollTo().performClick()
        toggle().performScrollTo().performClick()
        compose.onNodeWithText(dialogTitle).assertIsDisplayed()
        captureDialog("light")
        pressBack()
        assertPairingUnchanged(initial)
    }

    private fun shell(command: String): String = android.os.ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText().trim() }

    @Test fun theDialogTakesFocusFromAFieldWithItsKeyboardOpen() {
        // Emulators have a hardware keyboard, which otherwise keeps the soft one away.
        val setting = "secure show_ime_with_hard_keyboard"
        val before = shell("settings get $setting")
        shell("settings put $setting 1")
        try {
            val initial = internetPairing()
            screen(initial)
            openConnection()
            repeat(3) {
                compose.onNodeWithText(initial.connectionUrl!!).performScrollTo().performClick().assertIsFocused()
                compose.waitUntil("The field's keyboard opens", 10_000) { keyboardShowing(inDialog = false) }
                toggle().performScrollTo().performClick()
                compose.onNodeWithText(dialogTitle).assertIsDisplayed()
                waitForDialogFocus()
                compose.onNodeWithText("Cancel").performClick()
                assertPairingUnchanged(initial)
            }
        } finally {
            if (before == "null") shell("settings delete $setting") else shell("settings put $setting $before")
        }
    }

    @Test fun outsideTapDismissesWithoutChangingPairing() {
        val initial = internetPairing()
        screen(initial)
        openConnection()
        toggle().performClick()
        compose.onNodeWithText(dialogTitle).assertIsDisplayed()
        waitForDialogFocus()
        onView(isRootView()).inRoot(isDialogWindow()).perform(GeneralClickAction(Tap.SINGLE, { view ->
            val origin = IntArray(2)
            view.getLocationOnScreen(origin)
            // The dimmed page above the sheet, clear of the status bar.
            floatArrayOf(origin[0] + view.width / 2f, origin[1] + view.height * 0.2f)
        }, Press.FINGER))
        compose.waitForIdle()
        assertPairingUnchanged(initial)
    }

    private fun assertPrivatePairingTurnsOffSilently(url: String, local: Boolean = false) {
        val initial = HubRepositoryState(hasConnection = true, connectionUrl = url, allowPublicHttps = true, allowLocalNetwork = local)
        screen(initial)
        openConnection()
        toggle().performClick().assertIsOff()
        compose.onNodeWithText(dialogTitle).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, disabledCalls)
            assertEquals(initial.copy(allowPublicHttps = false), savedPairing)
        }
    }

    @Test fun tailscalePairingTurnsOffWithoutADialog() = assertPrivatePairingTurnsOffSilently("http://100.88.1.2:17321")

    @Test fun homeWifiPairingTurnsOffWithoutADialog() = assertPrivatePairingTurnsOffSilently("http://192.168.1.2:17321", local = true)

}
