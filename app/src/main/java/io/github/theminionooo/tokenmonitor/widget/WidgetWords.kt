package io.github.theminionooo.tokenmonitor.widget

import android.content.Context
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import kotlin.math.roundToInt

/** Measures the Usage widget's monospace text the way the launcher will draw it. Widths and heights are in dp. */
internal class WidgetWords(context: Context) {
    private val metrics = context.resources.displayMetrics
    private val paint = TextPaint()

    private fun paint(sp: Float, bold: Boolean = false, spacing: Float = 0f) = paint.apply {
        typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        // A TextView rounds its size to whole pixels, and monospace letters round with it.
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics).roundToInt().toFloat()
        letterSpacing = spacing
    }

    fun width(text: String, sp: Float, bold: Boolean = false, spacing: Float = 0f): Float =
        paint(sp, bold, spacing).measureText(text) / metrics.density

    fun fits(text: String, sp: Float, widthDp: Float, bold: Boolean = false, spacing: Float = 0f): Boolean =
        width(text, sp, bold, spacing) + 1f <= widthDp

    /** The largest size from [max] down to [min] that keeps [text] on one line, or null. */
    fun largest(text: String, max: Float, min: Float, widthDp: Float, bold: Boolean = false, spacing: Float = 0f): Float? =
        sizes(max, min).firstOrNull { fits(text, it, widthDp, bold, spacing) }

    /** The largest size that breaks [text] only between words and keeps every line within [heightDp]. */
    fun block(text: String, max: Float, widthDp: Float, heightDp: Float, bold: Boolean = false): Float =
        sizes(max, MIN_BLOCK_SP).firstOrNull { sp ->
            text.split(' ').all { fits(it, sp, widthDp, bold) } && height(text, sp, widthDp, bold) <= heightDp
        } ?: MIN_BLOCK_SP

    private fun height(text: String, sp: Float, widthDp: Float, bold: Boolean): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint(sp, bold), (widthDp * metrics.density).toInt().coerceAtLeast(1))
            .setIncludePad(false).setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
            .apply { if (Build.VERSION.SDK_INT >= 28) setUseLineSpacingFromFallbacks(true) }.build()
        return layout.height / metrics.density
    }

    private fun sizes(max: Float, min: Float) = generateSequence(max) { it - 1 }.takeWhile { it >= min }

    private companion object { const val MIN_BLOCK_SP = 7f }
}
