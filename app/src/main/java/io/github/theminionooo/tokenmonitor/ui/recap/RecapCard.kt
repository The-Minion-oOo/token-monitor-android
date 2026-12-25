package io.github.theminionooo.tokenmonitor.ui.recap

import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.RecapData
import io.github.theminionooo.tokenmonitor.ui.LocalUsageCurrency
import io.github.theminionooo.tokenmonitor.ui.appText
import kotlin.math.cos
import kotlin.math.sin

/** Points of one color and brightness, already turned to face the reader, in units of the tower's height. */
internal class TowerInk(val color: Int, val size: Float, val points: FloatArray)

/** The tower of days as flat points, so the shared picture never depends on the graphics chip. */
internal fun towerInk(scenes: RecapScenes): List<TowerInk> {
    scenes.form(Shape.Tower, byDay = false, byHeight = false)
    val turn = .55f
    val tilt = .3f
    val groups = HashMap<Pair<Int, Int>, MutableList<Float>>()
    for (i in 0 until SPARKS step 2) {
        val x = scenes.pos[i * 3]; val y = scenes.pos[i * 3 + 1]; val z = scenes.pos[i * 3 + 2]
        if (i % 14 == 0) continue
        val far = -x * sin(turn) + z * cos(turn)
        val size = scenes.col[i * 4 + 3]
        fun part(c: Int) = (scenes.col[i * 4 + c] * 255).toInt().coerceIn(0, 255)
        val color = (255 shl 24) or (part(0) shl 16) or (part(1) shl 8) or part(2)
        val zoom = 5.2f / (5.2f - far * cos(tilt) - y * sin(tilt))
        groups.getOrPut(color to if (size > 1.3f) 1 else 0) { mutableListOf() }.apply {
            add((x * cos(turn) + z * sin(turn)) * zoom); add(-(y * cos(tilt) - far * sin(tilt)) * zoom)
        }
    }
    return groups.map { (key, points) -> TowerInk(key.first, if (key.second == 1) 1.5f else 1f, points.toFloatArray()) }
}

@Composable
internal fun RecapCard(data: RecapData, ink: List<TowerInk>, showCost: Boolean, showNames: Boolean, square: Boolean, modifier: Modifier = Modifier) {
    val money = LocalUsageCurrency.current
    val hidden = appText(R.string.recap_hidden, "Hidden")
    val facts = buildList {
        add(appText(R.string.recap_card_tokens, "Tokens") to compact(data.tokens.toDouble()))
        add(appText(R.string.recap_card_active, "Active days") to data.active.toString())
        data.namedTools.firstOrNull()?.let { add(appText(R.string.recap_card_tool, "Top tool") to if (showNames) it.toolName() else hidden) }
        data.namedModels.firstOrNull()?.let { add(appText(R.string.recap_card_model, "Top model") to if (showNames) it.modelName() else hidden) }
        if (!square) add(appText(R.string.recap_streak, "Longest streak") to appText(R.string.recap_days, "%1\$s days", data.streak.last - data.streak.first + 1))
        if (showCost) add(appText(R.string.recap_card_value, "API value") to money.brief(data.cost))
        else if (!square && data.days.size >= 14) add(appText(R.string.recap_card_weekday, "Busiest weekday") to weekday(data.busiestWeekday))
    }
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1C4A43), Color(0xFF0D2422), Color(0xFF0A1415))))
            .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(22.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(appText(R.string.recap_card_title, "My %1\$s with AI", data.range.longTitle()), style = recapStyle(22, FontWeight.Black, 1.1f))
        if (io.github.theminionooo.tokenmonitor.domain.RecapChapter.Type in data.chapters) Text(data.type.title(), style = recapStyle(14).copy(color = RecapMuted))
        Box(Modifier.fillMaxWidth().weight(1f).drawBehind {
            val scale = minOf(size.height / 3.1f, size.width / 1.9f)
            drawIntoCanvas { canvas ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeCap = Paint.Cap.ROUND
                    if (Build.VERSION.SDK_INT >= 29) blendMode = BlendMode.PLUS else xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                }
                val save = canvas.nativeCanvas.save()
                canvas.nativeCanvas.translate(center.x, center.y)
                for (group in ink) {
                    paint.color = group.color
                    paint.alpha = 120
                    paint.strokeWidth = group.size * scale * .0125f
                    canvas.nativeCanvas.drawPoints(FloatArray(group.points.size) { group.points[it] * scale }, paint)
                }
                canvas.nativeCanvas.restoreToCount(save)
            }
        })
        facts.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = recapStyle(12).copy(color = RecapMuted))
                        Text(value, style = recapStyle(16, FontWeight.Bold, 1.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Token Monitor", style = recapStyle(12, FontWeight.Medium).copy(color = RecapMint))
    }
}
