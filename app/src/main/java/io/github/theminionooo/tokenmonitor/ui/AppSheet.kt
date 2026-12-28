package io.github.theminionooo.tokenmonitor.ui

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.github.theminionooo.tokenmonitor.R
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The app's one popup: a sheet from the bottom edge. Back, a tap outside, the close button and a swipe down all
 * dismiss it. [actions] receives a function that slides the sheet away first; without them there is one Done button.
 */
@Composable
internal fun AppSheet(
    title: String,
    onDismiss: () -> Unit,
    actions: (@Composable (close: () -> Unit) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val currentDismiss by rememberUpdatedState(onDismiss)
    val motion = LocalInteractionMotion.current
    val scope = rememberCoroutineScope()
    // How far the sheet is pushed down. It stays out of sight until its height is known and it can slide in.
    var entered by remember { mutableStateOf(!motion) }
    val shift = remember { Animatable(0f) }
    var height by remember { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                if (motion && height > 0) shift.animateTo(height.toFloat(), tween(180, easing = DesktopEaseOut))
                currentDismiss()
            }
        }
    }
    fun drag(by: Float) { if (!closing) scope.launch { shift.snapTo((shift.value + by).coerceAtLeast(0f)) } }
    fun release(velocity: Float) {
        if (shift.value > height * 0.28f || velocity > 1_600f) close()
        else if (!closing) scope.launch { shift.animateTo(0f, tween(if (motion) 180 else 0, easing = DesktopEaseOut)) }
    }

    // Starts once and waits for the height. Restarting when the height arrives would cancel the slide.
    LaunchedEffect(Unit) {
        if (entered) return@LaunchedEffect
        shift.snapTo(snapshotFlow { height }.first { it > 0 }.toFloat())
        entered = true
        shift.animateTo(0f, tween(260, easing = DesktopEaseOut))
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        SheetWindow()
        val palette = LocalPalette.current
        // Pulling a list that is already at its top moves the sheet instead.
        val pull = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y >= 0 || shift.value <= 0f) return Offset.Zero
                    val used = maxOf(available.y, -shift.value)
                    drag(used)
                    return Offset(0f, used)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y <= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
                    drag(available.y)
                    return Offset(0f, available.y)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (shift.value <= 0f) return Velocity.Zero
                    release(available.y)
                    return available
                }
            }
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }.clearAndSetSemantics { })
            Surface(
                color = palette.shell, contentColor = palette.ink, border = BorderStroke(1.dp, palette.strongLine),
                shape = (if (palette.depth == null) 20.dp else 26.dp).let { RoundedCornerShape(topStart = it, topEnd = it) },
                modifier = Modifier.padding(top = 24.dp).widthIn(max = 560.dp).fillMaxWidth()
                    .onSizeChanged { height = it.height }
                    .offset { IntOffset(0, if (entered) shift.value.roundToInt() else 20_000) }
                    .nestedScroll(pull)
                    .semantics { paneTitle = title },
            ) {
                Column(Modifier.imePadding().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                    Column(Modifier.draggable(rememberDraggableState { drag(it) }, Orientation.Vertical, onDragStopped = { release(it) })) {
                        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 9.dp).size(36.dp, 4.dp).background(palette.muted.copy(alpha = 0.55f), CircleShape))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).semantics { heading() })
                            IconButton(onClick = close, modifier = Modifier.offset(x = 12.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = appText(R.string.ui_close_bbfa7, "Close"), tint = Muted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 16.dp)) { content() }
                    if (actions != null) actions(close) else SheetActions { SheetButton(appText(R.string.sheet_done, "Done"), close) }
                }
            }
        }
    }
}

/** Draws behind the system bars like the rest of the app, over a dimmed page. */
@Composable
private fun SheetWindow() {
    val view = LocalView.current
    val light = LocalPalette.current.isLight
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setDimAmount(0.5f)
        // Newer Android moves the keyboard through insets; older versions still need the window to shrink.
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 30) window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = light
        }
    }
}

internal enum class SheetButtonKind { Primary, Plain, Danger }

@Composable
internal fun SheetButton(label: String, onClick: () -> Unit, kind: SheetButtonKind = SheetButtonKind.Primary, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val size = modifier.heightIn(min = 48.dp)
    val text = @Composable { Text(label, textAlign = TextAlign.Center) }
    when (kind) {
        SheetButtonKind.Plain -> OutlinedButton(onClick, size, enabled) { text() }
        SheetButtonKind.Primary -> Button(onClick, size, enabled) { text() }
        SheetButtonKind.Danger -> Button(onClick, size, enabled, colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color(0xFF2A0D12))) { text() }
    }
}

/** Equal buttons side by side, or full-width ones under each other when a label needs more room. */
@Composable
internal fun SheetActions(buttons: @Composable () -> Unit) = Layout(buttons, Modifier.fillMaxWidth()) { measurables, constraints ->
    val gap = 10.dp.roundToPx()
    val each = (constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size.coerceAtLeast(1)
    val beside = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= each }
    val width = if (beside) each else constraints.maxWidth
    val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
    val height = if (beside) placeables.maxOfOrNull { it.height } ?: 0 else placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
    layout(constraints.maxWidth, height) {
        var position = 0
        // Stacked, the main button comes first, where the thumb and the eye expect it.
        (if (beside) placeables else placeables.reversed()).forEach { button ->
            if (beside) { button.placeRelative(position, 0); position += each + gap } else { button.placeRelative(0, position); position += button.height + gap }
        }
    }
}

/** A short question. Cancel has the focus, so a keyboard's Enter never confirms by accident, and an open on-screen keyboard goes away. */
@Composable
internal fun ConfirmSheet(title: String, detail: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    val cancelFocus = remember { FocusRequester() }
    AppSheet(title, onDismiss, actions = { close ->
        val windowFocused = LocalWindowInfo.current.isWindowFocused
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The keyboard of a field on the page behind must not follow the focus into this window.
        val keepKeyboardHidden: () -> Unit = {
            window?.run {
                setSoftInputMode((attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE.inv()) or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            }
        }
        SideEffect { keepKeyboardHidden() }
        SheetActions {
            SheetButton(appText(R.string.ui_cancel_77dfd, "Cancel"), close, SheetButtonKind.Plain, modifier = Modifier.focusProperties { canFocus = true }.focusRequester(cancelFocus))
            SheetButton(confirm, onConfirm, if (danger) SheetButtonKind.Danger else SheetButtonKind.Primary)
        }
        LaunchedEffect(windowFocused) {
            // Compose sets the window up again after it opens, so the SideEffect alone can be undone.
            keepKeyboardHidden()
            cancelFocus.requestFocus()
            if (windowFocused) {
                // Android restores its own idea of focus as the window becomes active, so ask once more after it.
                withFrameNanos { }
                cancelFocus.requestFocus()
            }
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(detail, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
