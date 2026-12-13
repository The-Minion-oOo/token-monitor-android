package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.theminionooo.tokenmonitor.data.storage.ReduceMotionMode
import kotlinx.coroutines.delay

/*
 * Interaction motion shared by every screen: rolling values, the slow clock, chevrons, and chart reveals.
 */
/**
 * Rolls a displayed value toward [target] like the desktop counters. A change while a
 * roll is in flight continues from the value currently on screen, so live Hub events
 * never snap. With motion reduced, the value lands immediately.
 */
@Composable
internal fun rememberRollingValue(target: Double, durationMs: Int = 520): Double {
    val motionEnabled = LocalInteractionMotion.current
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target, motionEnabled) {
        val shown = from + (to - from) * progress.value
        from = shown
        to = target
        if (!motionEnabled) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = DesktopEaseOut))
    }
    return from + (to - from) * progress.value
}

/** A slowly ticking wall clock so "Reset 1h 59m" and "5m ago" labels stay honest between Hub events. */
internal val LocalNow = compositionLocalOf { System.currentTimeMillis() }

@Composable
internal fun rememberNow(periodMs: Long = 30_000L): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(periodMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

internal fun interactionMotionEnabled(mode: ReduceMotionMode, systemAnimationsEnabled: Boolean): Boolean = when (mode) {
    ReduceMotionMode.System -> systemAnimationsEnabled
    ReduceMotionMode.On -> false
    ReduceMotionMode.Off -> true
}

@Composable
internal fun rememberChevronRotation(expanded: Boolean): Float {
    val motionEnabled = LocalInteractionMotion.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(if (motionEnabled) 220 else 0, easing = DesktopEaseOut),
        label = "chevron",
    )
    return rotation
}

/**
 * Charts grow in from the baseline when a view, range, or mode opens, then hold still.
 * Live Hub events only move the bars that changed; the reveal is keyed on [key].
 */
@Composable
internal fun rememberChartReveal(key: Any?): Float {
    val motionEnabled = LocalInteractionMotion.current
    val reveal = remember { Animatable(if (motionEnabled) 0f else 1f) }
    LaunchedEffect(key, motionEnabled) {
        if (!motionEnabled) {
            reveal.snapTo(1f)
        } else {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(480, easing = DesktopEaseOut))
        }
    }
    return reveal.value
}
