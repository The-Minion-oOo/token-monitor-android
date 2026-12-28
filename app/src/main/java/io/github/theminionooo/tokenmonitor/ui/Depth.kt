package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What a layered theme adds to the flat look: light behind the page, raised cards and quiet colours. A theme
 * without it draws exactly as before, because every helper here then changes nothing.
 */
internal data class Depth(
    /** The light in the top left corner and at the right edge. */
    val glows: Pair<Color, Color>,
    val cardTop: Color,
    val cardBottom: Color,
    /** The bright top edge of a card, and the thin line around the rest of it. */
    val edge: Color,
    val line: Color,
    val shadow: Color,
    val track: Color,
    val thumbTop: Color,
    val thumbBottom: Color,
    val onThumb: Color,
    /** Green, blue, clay, sand, lilac and rose, in the order lists and settings use them. */
    val hues: List<Color>,
    /** Vendor colours move this far towards [calm], so none of them shouts. */
    val calm: Color,
    val calmBy: Float,
) {
    fun soft(color: Color): Color = lerp(color, calm, calmBy)
    fun hue(index: Int): Color = hues[index.mod(hues.size)]
}

internal val CardShape = RoundedCornerShape(18.dp)

/** Opaque on purpose: Android draws a shadow through anything you can see through. */
internal fun Modifier.depthCard(depth: Depth, shape: Shape = CardShape, elevation: Dp = 7.dp): Modifier = this
    .shadow(elevation, shape, ambientColor = depth.shadow, spotColor = depth.shadow)
    .background(Brush.verticalGradient(listOf(depth.cardTop, depth.cardBottom)), shape)
    .border(1.dp, Brush.verticalGradient(listOf(depth.edge, depth.line)), shape)
    .clip(shape)

/** A raised card in a layered theme; nothing in the others. Goes before the click, so the whole card answers. */
@Composable
internal fun Modifier.layerCard(): Modifier = LocalPalette.current.depth?.let { depthCard(it) } ?: this

/** The same card in a list that leaves no space between its rows. */
@Composable
internal fun Modifier.listCard(): Modifier = if (LocalPalette.current.depth != null) padding(bottom = 8.dp).layerCard() else this

/** The room inside such a card. */
@Composable
internal fun Modifier.cardInset(horizontal: Dp = 13.dp, vertical: Dp = 11.dp): Modifier =
    if (LocalPalette.current.depth != null) padding(horizontal = horizontal, vertical = vertical) else this

/** Where the lines under a row's bar begin: below the name in the flat themes, at the card's own edge beside the larger icon tile. */
@Composable
internal fun rowIndent(): Dp = if (LocalPalette.current.depth == null) 20.dp else 0.dp

/** A card and its tile leave a name less room than a flat row, so a long one may take a second line beside the two figures. */
@Composable
internal fun rowNameLines(): Int = if (LocalPalette.current.depth == null) 1 else 2

/** Wraps "a b · c d" only between its parts, never inside one. */
internal fun wrapBetweenParts(text: String): String =
    text.split(" · ").joinToString("\u00A0· ") { it.replace(' ', '\u00A0') }

/** The line under a row. Cards already end by themselves. */
@Composable
internal fun RowDivider() { if (LocalPalette.current.depth == null) HorizontalDivider(color = Line) }

/** Keeps a chart and its legend on one card. In the other themes its parts stay in the page's own column. */
@Composable
internal fun ColumnScope.CardGroup(content: @Composable ColumnScope.() -> Unit) {
    if (LocalPalette.current.depth == null) content()
    else Column(Modifier.fillMaxWidth().layerCard().cardInset(), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** A tinted square behind an icon. */
@Composable
internal fun IconTile(color: Color, size: Dp = 32.dp, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(size * 0.3f)
    Box(Modifier.size(size).background(Brush.linearGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.15f))), shape).border(1.dp, color.copy(alpha = 0.26f), shape), contentAlignment = Alignment.Center) { content() }
}

/** The page behind everything: the flat themes' gradient, or soft light in two corners. */
internal fun Modifier.pageBackground(palette: Palette): Modifier {
    val depth = palette.depth ?: return background(Brush.linearGradient(colorStops = arrayOf(0f to palette.gradientTop, 0.38f to palette.shell, 1f to palette.gradientBottom)))
    return drawWithCache {
        val base = Brush.verticalGradient(0f to palette.shell, 0.75f to palette.gradientBottom)
        // Both fade out above the footer, which is solid in the bottom colour.
        val left = Brush.radialGradient(listOf(depth.glows.first, depth.glows.first.copy(alpha = 0f)), Offset.Zero, size.width * 1.05f)
        val right = Brush.radialGradient(listOf(depth.glows.second, depth.glows.second.copy(alpha = 0f)), Offset(size.width * 1.08f, size.height * 0.26f), size.width * 0.95f)
        onDrawBehind {
            drawRect(base)
            drawRect(left)
            drawRect(right)
        }
    }
}
