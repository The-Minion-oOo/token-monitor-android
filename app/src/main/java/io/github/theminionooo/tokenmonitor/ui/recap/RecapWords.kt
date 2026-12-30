package io.github.theminionooo.tokenmonitor.ui.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency
import io.github.theminionooo.tokenmonitor.domain.RecapChapter
import io.github.theminionooo.tokenmonitor.domain.RecapData
import io.github.theminionooo.tokenmonitor.domain.RecapRange
import io.github.theminionooo.tokenmonitor.domain.RecapShare
import io.github.theminionooo.tokenmonitor.domain.RecapStep
import io.github.theminionooo.tokenmonitor.domain.RecapType
import io.github.theminionooo.tokenmonitor.ui.AppLanguage
import io.github.theminionooo.tokenmonitor.ui.LocalUsageCurrency
import io.github.theminionooo.tokenmonitor.ui.appText
import io.github.theminionooo.tokenmonitor.ui.displayName
import io.github.theminionooo.tokenmonitor.ui.formatCompactTokens
import io.github.theminionooo.tokenmonitor.ui.formatPercent
import io.github.theminionooo.tokenmonitor.ui.formatShortCost
import io.github.theminionooo.tokenmonitor.ui.formatTokens
import io.github.theminionooo.tokenmonitor.ui.formatUsageCost
import io.github.theminionooo.tokenmonitor.ui.monthDayFormat
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as NameStyle
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal val RecapInk = Color.White
internal val RecapMuted = Color(0xFFDDE3EA)
internal val RecapMint = Color(0xFFB7EAD4)
/** Behind every word over a scene. White on it stays above 10:1 even over a pure white flash. */
internal val RecapGround = Color(0xDB070A0E)

// ---- names and numbers
internal fun RecapRange.title(): String = month?.let { it.month.getDisplayName(NameStyle.FULL_STANDALONE, AppLanguage.locale()) } ?: year.toString()
internal fun RecapRange.longTitle(): String = month?.let { "${title()} $year" } ?: title()
internal fun RecapData.stepName(step: RecapStep, short: Boolean = false): String =
    if (range.month != null) appText(R.string.recap_week_number, "Week %1\$s", step.index + 1)
    else step.start.month.getDisplayName(if (short) NameStyle.SHORT_STANDALONE else NameStyle.FULL_STANDALONE, AppLanguage.locale())
internal fun weekday(index: Int, short: Boolean = false): String =
    DayOfWeek.of(index + 1).getDisplayName(if (short) NameStyle.SHORT_STANDALONE else NameStyle.FULL_STANDALONE, AppLanguage.locale())
internal fun LocalDate.brief(): String = format(monthDayFormat)
internal fun RecapShare.toolName(): String = name?.displayName() ?: appText(R.string.ui_other_tools_e9c83, "Other tools")
internal fun RecapShare.modelName(): String = name ?: appText(R.string.ui_other_models_6b641, "Other models")
internal fun compact(tokens: Double): String = formatCompactTokens(tokens.roundToLong())
internal fun tenths(value: Double): String = String.format(Locale.US, if (value >= 100) "%.0f" else "%.1f", value)
internal fun percent(share: Double): String = if (share > 0 && share < .01) "<1%" else formatPercent(share * 100)
internal fun UsageCurrency.brief(usd: Double): String {
    val value = usd * rate
    return when {
        !value.isFinite() || value < 100 -> formatUsageCost(usd, 0, compact = true, this)
        value >= 10_000 -> formatShortCost(usd, 0, this)
        else -> NumberFormat.getCurrencyInstance(Locale.US).also { it.currency = Currency.getInstance(code); it.maximumFractionDigits = 0 }.format(value)
    }
}
internal fun RecapType.title(): String = when (this) {
    RecapType.Sprinter -> appText(R.string.recap_type_sprinter, "The Sprinter")
    RecapType.Marathoner -> appText(R.string.recap_type_marathoner, "The Marathoner")
    RecapType.Specialist -> appText(R.string.recap_type_specialist, "The Specialist")
    RecapType.Weekender -> appText(R.string.recap_type_weekender, "The Weekender")
    RecapType.Explorer -> appText(R.string.recap_type_explorer, "The Explorer")
}
private fun RecapData.typeReason(): String = when (type) {
    RecapType.Sprinter -> appText(R.string.recap_type_sprinter_why, "A tenth of your days did %1\$s of the work.", percent(burst))
    RecapType.Marathoner -> appText(R.string.recap_type_marathoner_why, "You kept going %1\$s days in a row.", streak.last - streak.first + 1)
    RecapType.Specialist -> appText(R.string.recap_type_specialist_why, "%1\$s of your work went through %2\$s.", percent(tools[0].share), tools[0].toolName())
    RecapType.Weekender -> appText(R.string.recap_type_weekender_why, "%1\$s of your work was on weekends.", percent(weekendShare))
    RecapType.Explorer -> appText(R.string.recap_type_explorer_why, "You spread your work over %1\$s tools.", toolCount)
}
internal fun RecapChapter.title(month: Boolean): String = when (this) {
    RecapChapter.Open -> "Token Monitor"
    RecapChapter.Period -> if (month) appText(R.string.recap_the_month, "The month") else appText(R.string.recap_the_year, "The year")
    RecapChapter.City -> appText(R.string.recap_city, "Your city")
    RecapChapter.Tools -> appText(R.string.recap_tools, "Your tools")
    RecapChapter.Race -> appText(R.string.recap_race, "The race")
    RecapChapter.Models -> appText(R.string.recap_models, "Your models")
    RecapChapter.Week -> appText(R.string.recap_week, "Your week")
    RecapChapter.Peak -> appText(R.string.recap_peak, "Biggest day")
    RecapChapter.Streak -> appText(R.string.recap_streak, "Longest streak")
    RecapChapter.Time -> appText(R.string.recap_time, "Active time")
    RecapChapter.Value -> appText(R.string.recap_value, "Value")
    RecapChapter.Type -> appText(R.string.recap_type, "Your type")
    RecapChapter.Share -> appText(R.string.ui_share_09ca5, "Share")
}

// ---- pieces
internal fun recapStyle(size: Int, weight: FontWeight = FontWeight.Normal, line: Float = 1.3f) =
    TextStyle(fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = (size * line).sp, fontWeight = weight, color = RecapInk, fontFeatureSettings = "tnum")

private fun settle(x: Float) = 1 - (1 - x.unit()).let { it * it * it }

/** Slides a line in [after] seconds into the current beat. Plain alpha, because offscreen layers crash some GPUs. */
@Composable
internal fun Modifier.arriving(player: RecapPlayer, after: Float = 0f): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    val k = if (player.still) 1f else settle((player.time - player.beatStart - after) / .5f)
    alpha = k
    translationY = (1 - k) * 18.dp.toPx()
}

/** Text whose figures count up from zero. [text] gets how much of the figure to show. Screen readers hear only the final text. */
@Composable
private fun Counting(player: RecapPlayer, style: TextStyle, modifier: Modifier = Modifier, seconds: Float = 1.4f, align: TextAlign? = null, text: (Double) -> String) {
    val shown by remember(player, player.chapter, player.beat, player.asking) {
        derivedStateOf { text(if (player.still) 1.0 else settle((player.time - player.beatStart - .15f) / seconds).toDouble()) }
    }
    val final = text(1.0)
    Text(shown, modifier.clearAndSetSemantics { this.text = AnnotatedString(final) }, style = style, textAlign = align)
}

/** Full width, because a tightly spaced Hindi or Bengali line measures narrower than it draws and would break its last word. */
@Composable
internal fun Big(player: RecapPlayer, seconds: Float = 1.4f, text: (Double) -> String) =
    Counting(player, recapStyle(34, FontWeight.Black, 1.08f).copy(letterSpacing = (-.02).em), Modifier.fillMaxWidth().arriving(player).semantics { heading() }, seconds, text = text)

@Composable
internal fun Note(player: RecapPlayer, text: String) = Text(text, Modifier.padding(top = 8.dp).arriving(player, .25f), style = recapStyle(16).copy(color = RecapMuted))

@Composable
private fun Huge(player: RecapPlayer, text: (Double) -> String) =
    Counting(player, recapStyle(64, FontWeight.Black, 1.05f).copy(letterSpacing = (-.03).em), Modifier.fillMaxWidth().padding(vertical = 10.dp).arriving(player), align = TextAlign.Center, text = text)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(player: RecapPlayer, vararg facts: Pair<String, (Double) -> String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.toList().chunked(2).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { c, (label, value) ->
                    Column(Modifier.weight(1f).fillMaxHeight().arriving(player, .3f + (r * 2 + c) * .09f).background(Color(0xE6121821), RoundedCornerShape(13.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(13.dp)).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Counting(player, recapStyle(19, FontWeight.Black, 1.15f), text = value)
                        Text(label, style = recapStyle(13, line = 1.25f).copy(color = RecapMuted))
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(player: RecapPlayer, rows: List<Triple<Color, String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        rows.forEachIndexed { i, (color, name, value) ->
            Row(Modifier.fillMaxWidth().arriving(player, .3f + i * .09f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(11.dp).background(color, RoundedCornerShape(3.dp)))
                Text(name, Modifier.weight(1f), style = recapStyle(15, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, style = recapStyle(14, FontWeight.Bold), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun RecapButton(label: String, modifier: Modifier = Modifier, filled: Boolean = false, chosen: Boolean? = null, onClick: () -> Unit) {
    val on = filled || chosen == true
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) RecapMint else Color(0xE6121821))
            .border(1.dp, if (on) RecapMint else Color(0x80FFFFFF), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick).semantics { if (chosen != null) selected = chosen }.padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = recapStyle(15, if (on) FontWeight.Bold else FontWeight.Medium).copy(color = if (on) Color(0xFF17201C) else RecapInk), textAlign = TextAlign.Center) }
}

@Composable
private fun Axis(player: RecapPlayer, first: String, second: String, at: Double, order: Int) {
    val target = at.toFloat().coerceIn(.04f, .96f)
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).arriving(player, .3f + order * .15f)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first, style = recapStyle(14, if (at < .5) FontWeight.Bold else FontWeight.Normal))
            Text(second, style = recapStyle(14, if (at >= .5) FontWeight.Bold else FontWeight.Normal))
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(14.dp).drawBehind {
            val k = if (player.still) 1f else settle((player.time - player.beatStart - .5f) / .9f)
            drawRoundRect(Color(0x66FFFFFF), Offset(0f, center.y - 2.dp.toPx()), Size(size.width, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            drawCircle(RecapMint, 7.dp.toPx(), Offset(size.width * (.5f + (target - .5f) * k), center.y))
        })
    }
}

// ---- the words of each chapter
@Composable
internal fun ChapterHead(player: RecapPlayer) {
    val d = player.data
    val month = d.range.month != null
    val money = LocalUsageCurrency.current
    fun count(value: Double, q: Double) = compact(value * q)
    Column {
        when (player.chapter) {
            RecapChapter.Open -> {
                Big(player) { appText(R.string.recap_open_head, "Your %1\$s, in %2\$s sparks", d.range.title(), formatTokens((SPARKS * it).roundToLong())) }
                if (d.tokens >= SPARKS) compact(d.tokens / SPARKS.toDouble()).let { each ->
                    Note(player, if (player.film) appText(R.string.recap_film_open, "Each one is about %1\$s tokens.", each) else appText(R.string.recap_open_note, "Each one is about %1\$s tokens. Touch them.", each))
                }
            }
            RecapChapter.Period -> {
                val visited = player.visited
                if (visited != null) {
                    val day = d.days[visited]
                    Text(if (day.tokens > 0) appText(R.string.recap_tokens_count, "%1\$s tokens", compact(day.tokens.toDouble())) else appText(R.string.recap_day_off, "A day off"),
                        style = recapStyle(34, FontWeight.Black, 1.08f))
                    Text(listOfNotNull("${weekday(day.date.dayOfWeek.ordinal)}, ${day.date.brief()}", money.brief(day.cost).takeIf { d.priced && day.tokens > 0 }).joinToString(" · "),
                        Modifier.padding(top = 8.dp), style = recapStyle(16).copy(color = RecapMuted))
                } else if (player.beat == 0) {
                    val sums = remember(d) { var sum = 0L; LongArray(d.days.size) { sum += d.days[it].tokens; sum } }
                    val at by remember(player) { derivedStateOf { (player.time / player.climb * d.days.size).toInt().coerceIn(0, d.days.lastIndex) } }
                    Text(formatTokens(sums[at]), Modifier.clearAndSetSemantics { }, style = recapStyle(34, FontWeight.Black, 1.08f))
                    Text(d.days[at].date.brief(), Modifier.padding(top = 8.dp).clearAndSetSemantics { }, style = recapStyle(16).copy(color = RecapMuted))
                } else {
                    Big(player) { appText(R.string.recap_tokens_count, "%1\$s tokens", compact(d.tokens.toDouble())) }
                    Note(player, if (player.film) appText(R.string.recap_film_period, "Each spoke is a day, colored by tool.") else appText(R.string.recap_period_note, "Each spoke is a day, colored by tool. Slide up or down to visit one."))
                }
            }
            RecapChapter.City -> if (player.beat == 0) {
                val step = d.steps[player.passing]
                val peak = d.days[d.peak]
                Text(if (player.atPeak) appText(R.string.recap_tallest_head, "%1\$s, your tallest", peak.date.brief()) else d.stepName(step), style = recapStyle(34, FontWeight.Black, 1.08f))
                Text(listOfNotNull(
                    appText(R.string.recap_tokens_count, "%1\$s tokens", compact((if (player.atPeak) peak.tokens else step.tokens).toDouble())),
                    money.brief(if (player.atPeak) peak.cost else step.cost).takeIf { d.priced },
                    if (player.atPeak) appText(R.string.recap_usual_times, "%1\$s× a usual day", tenths(peak.tokens / d.usual)) else null,
                ).joinToString(" · "), Modifier.padding(top = 8.dp), style = recapStyle(16).copy(color = RecapMuted))
            } else {
                Big(player) { appText(R.string.recap_city_end, "You built %1\$s of them", (d.active * it).roundToInt()) }
                Note(player, if (player.film) appText(R.string.recap_film_city, "%1\$s tokens in %2\$s.", compact(d.tokens.toDouble()), d.range.title()) else appText(R.string.recap_city_end_note, "%1\$s tokens in %2\$s. Slide up or down to drive again.", compact(d.tokens.toDouble()), d.range.title()))
            }
            RecapChapter.Tools -> if (player.toolGuess == null) {
                Big(player) { appText(R.string.recap_ask_tool, "Which tool did the most work?") }
                Note(player, appText(R.string.recap_ask_tool_note, "Go with your gut."))
            } else {
                val top = d.tools[0]
                Big(player) {
                    if (player.film) appText(R.string.recap_film_tool, "%1\$s did %2\$s of the work", top.toolName(), percent(top.share * it))
                    else if (player.toolGuess == 0) appText(R.string.recap_tool_right, "You knew. %1\$s did %2\$s", top.toolName(), percent(top.share * it))
                    else appText(R.string.recap_tool_wrong, "It was %1\$s, with %2\$s", top.toolName(), percent(top.share * it))
                }
                Note(player, appText(R.string.recap_tool_note, "Every arm of the galaxy is a tool."))
            }
            RecapChapter.Race -> if (player.beat == 0) Big(player) { appText(R.string.recap_race_head, "Here is how it happened") } else {
                val flip = d.takeover
                Big(player) {
                    if (flip != null) appText(R.string.recap_took_lead, "%1\$s took the lead in %2\$s", d.tools[flip.second].toolName(), d.stepName(flip.third))
                    else appText(R.string.recap_kept_lead, "%1\$s never lost the lead", d.tools[0].toolName())
                }
            }
            RecapChapter.Models -> if (player.beat == 0) {
                Big(player) { if (month) appText(R.string.recap_models_weeks, "A favorite for every week") else appText(R.string.recap_models_months, "A favorite for every month") }
                val step = d.steps[player.passing]
                Text(listOfNotNull(d.stepName(step), d.models.getOrNull(step.leadModel)?.modelName(), compact(step.tokens.toDouble())).joinToString(" · "),
                    Modifier.padding(top = 8.dp), style = recapStyle(16, FontWeight.Medium).copy(color = RecapMuted))
            } else Big(player) {
                if (d.modelSwitches == 0) appText(R.string.recap_model_stayed, "%1\$s stayed your favorite", d.models[0].modelName())
                else if (d.modelSwitches == 1) appText(R.string.recap_model_once, "Your favorite changed once")
                else appText(R.string.recap_model_changed, "Your favorite changed %1\$s×", (d.modelSwitches * it).roundToInt())
            }
            RecapChapter.Week -> {
                val best = weekday(d.busiestWeekday)
                val guess = player.dayGuess
                if (guess == null) {
                    Big(player) { appText(R.string.recap_ask_day, "Which weekday was your busiest?") }
                    Note(player, appText(R.string.recap_ask_day_note, "Tap a petal."))
                } else Big(player) {
                    when (guess) {
                        d.busiestWeekday -> appText(R.string.recap_day_right, "Right. %1\$s it is", best)
                        -1 -> best
                        else -> appText(R.string.recap_day_wrong, "Not %1\$s. %2\$s", weekday(guess), best)
                    }
                }
            }
            RecapChapter.Peak -> {
                val peak = d.days[d.peak]
                when (player.beat) {
                    0 -> { Big(player) { appText(R.string.recap_peak_usual, "Most days looked like this") }; Note(player, appText(R.string.recap_about, "About %1\$s tokens.", compact(d.usual))) }
                    1 -> Big(player) { appText(R.string.recap_peak_then, "Then came %1\$s", peak.date.brief()) }
                    else -> {
                        Big(player) { appText(R.string.recap_worth, "Worth %1\$s usual days", tenths(peak.tokens / d.usual * it)) }
                        val beaten = d.beaten
                        Note(player, if (beaten != null) appText(R.string.recap_beat, "%1\$s beat all of %2\$s on its own.", peak.date.brief(), d.stepName(beaten))
                            else "${weekday(peak.date.dayOfWeek.ordinal)}, ${peak.date.brief()}")
                    }
                }
            }
            RecapChapter.Streak -> if (player.beat == 0) Big(player) { appText(R.string.recap_streak_head, "You kept showing up") } else {
                Big(player) { appText(R.string.recap_streak_days, "%1\$s days without a break", d.streak.last - d.streak.first + 1) }
                Note(player, appText(R.string.recap_streak_note, "%1\$s to %2\$s. Every bead is a day.", d.days[d.streak.first].date.brief(), d.days[d.streak.last].date.brief().trimEnd('.')))
            }
            RecapChapter.Time -> if (player.beat == 0) Big(player) { appText(R.string.recap_time_head, "All those sessions add up") } else {
                Big(player, seconds = if (player.beat == 1) 5f else .2f) { appText(R.string.recap_hours, "%1\$s hours", formatTokens((d.hours * it).roundToLong())) }
                Note(player, if (player.beat == 2 && d.hours >= 48) appText(R.string.recap_full_days, "That is %1\$s full days, non-stop.", (d.hours / 24).toInt()) else appText(R.string.recap_time_note, "of AI at work"))
            }
            RecapChapter.Value -> d.value?.let { value ->
                if (player.beat == 0) Big(player) { appText(R.string.recap_value_cost, "Your plans cost %1\$s", money.brief(value.paidUsd)) }
                else Big(player) { appText(R.string.recap_value_return, "Your plans returned %1\$s× their price", tenths(value.multiple)) }
            }
            RecapChapter.Type -> if (player.beat == 0) Big(player) { appText(R.string.recap_type_head, "So, what does that make you?") } else {
                Big(player) { d.type.title() }
                Note(player, d.typeReason())
            }
            RecapChapter.Share -> Unit
        }
    }
}

/** True when the chapter has something at the bottom right now, so its backing is only drawn then. */
internal fun RecapPlayer.hasFoot(): Boolean = when (chapter) {
    // The first page of a video has no buttons.
    RecapChapter.Open -> !film
    RecapChapter.City, RecapChapter.Tools, RecapChapter.Value, RecapChapter.Streak -> true
    RecapChapter.Period, RecapChapter.Race, RecapChapter.Models, RecapChapter.Peak, RecapChapter.Type -> beat > 0
    RecapChapter.Week -> dayGuess != null
    RecapChapter.Time -> beat > 1
    RecapChapter.Share -> false
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChapterFoot(player: RecapPlayer, toolColors: List<Color>, modelColors: List<Color>, openButtons: @Composable () -> Unit) {
    val d = player.data
    val month = d.range.month != null
    val money = LocalUsageCurrency.current
    val topStep = if (month) appText(R.string.recap_top_week, "busiest week") else appText(R.string.recap_top_month, "busiest month")
    val apiPrices = appText(R.string.recap_api_prices, "at API prices")
    fun List<Pair<String, (Double) -> String>?>.show() = filterNotNull().toTypedArray()
    when (player.chapter) {
        RecapChapter.Open -> openButtons()
        RecapChapter.Period -> if (player.beat > 0) Chips(player, *listOf(
            appText(R.string.recap_active_days, "active days of %1\$s", d.days.size) to { q: Double -> (d.active * q).roundToInt().toString() },
            if (d.priced) apiPrices to { q: Double -> money.brief(d.cost * q) } else null,
            if (d.steps.size > 1) topStep to { _: Double -> d.stepName(d.steps[d.topStep]) } else null,
            d.growth?.takeIf { it < 10 }?.let { g -> appText(R.string.recap_growth, "second half against first") to { _: Double -> (if (g > 0) "+" else "") + formatPercent(g * 100) } },
        ).show())
        RecapChapter.City -> if (player.beat == 0) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(appText(R.string.recap_city_note, "Each building is one day. Taller is busier."), style = recapStyle(15).copy(color = RecapMuted))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                d.tools.forEachIndexed { i, tool ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(10.dp).background(toolColors[i], RoundedCornerShape(2.dp)))
                        Text(tool.toolName(), style = recapStyle(13, FontWeight.Medium))
                    }
                }
            }
        } else Chips(player, *listOf(
            appText(R.string.recap_tallest, "tallest, %1\$s", d.days[d.peak].date.brief()) to { q: Double -> compact(d.days[d.peak].tokens * q) },
            appText(R.string.recap_usual_building, "a usual building") to { q: Double -> compact(d.usual * q) },
            if (d.active < d.days.size) appText(R.string.recap_empty_lots, "empty lots, your days off") to { q: Double -> ((d.days.size - d.active) * q).roundToInt().toString() } else null,
            if (d.steps.size > 1) topStep to { _: Double -> d.stepName(d.steps[d.topStep]) } else null,
        ).show())
        RecapChapter.Tools -> if (player.toolGuess == null) {
            // Shuffled the same way for everyone, so the order gives nothing away.
            val order = remember(d) { d.namedTools.indices.take(4).sortedBy { (d.tokens + it * 7919) * 31 % 97 } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                order.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { i -> RecapButton(d.tools[i].toolName(), Modifier.weight(1f)) { player.guessTool(i) } }
                    }
                }
            }
        } else Legend(player, d.tools.mapIndexed { i, t -> Triple(toolColors[i], t.toolName(), listOfNotNull(compact(t.tokens), money.brief(t.cost).takeIf { d.priced && t.cost > 0 }, percent(t.share)).joinToString(" · ")) })
        RecapChapter.Race -> if (player.beat > 0) {
            val flip = d.takeover
            Note(player, if (flip != null) appText(R.string.recap_before, "%1\$s was ahead until then.", d.tools[flip.first].toolName())
                else appText(R.string.recap_second, "%1\$s finished second.", d.tools[1].toolName()))
        }
        RecapChapter.Models -> if (player.beat > 0) Legend(player, d.models.mapIndexed { i, m ->
            Triple(modelColors[i], m.modelName(), listOfNotNull(compact(m.tokens), money.brief(m.cost).takeIf { d.priced && m.cost > 0 }, percent(m.share)).joinToString(" · "))
        })
        RecapChapter.Week -> if (player.dayGuess != null) Chips(player,
            appText(R.string.recap_average_weekday, "on an average %1\$s", weekday(d.busiestWeekday)) to { q -> compact(d.weekdays[d.busiestWeekday] * q) },
            appText(R.string.recap_weekend_share, "of your work was on weekends") to { q -> percent(d.weekendShare * q) },
            appText(R.string.recap_quietest, "quietest day") to { _ -> weekday(d.quietestWeekday) },
            appText(R.string.recap_against_average, "against an average day") to { q -> tenths(d.weekdays[d.busiestWeekday] / (d.tokens / d.days.size.toDouble()) * q) + "×" },
        )
        RecapChapter.Peak -> {
            val peak = d.days[d.peak]
            if (player.beat == 1) Huge(player) { compact(peak.tokens * it) }
            if (player.beat == 2) Chips(player, *listOf(
                appText(R.string.recap_tokens, "tokens") to { _: Double -> compact(peak.tokens.toDouble()) },
                if (d.priced) apiPrices to { q: Double -> money.brief(peak.cost * q) } else null,
                if (peak.activeMs > 0) appText(R.string.recap_hours_active, "hours active") to { q: Double -> tenths(peak.activeMs / 3_600_000.0 * q) } else null,
                appText(R.string.recap_of_whole, "of the whole period") to { q: Double -> percent(peak.tokens / d.tokens.toDouble() * q) },
            ).show())
        }
        RecapChapter.Streak -> {
            val run = d.days.slice(d.streak)
            if (player.beat == 0) Huge(player) { (run.size * it).roundToInt().toString() }
            else Chips(player,
                appText(R.string.recap_streak_tokens, "tokens in that run") to { q -> compact(run.sumOf { it.tokens } * q) },
                appText(R.string.recap_streak_active, "of all days were active") to { q -> percent(d.active / d.days.size.toDouble() * q) })
        }
        RecapChapter.Time -> if (player.beat == 2) Chips(player,
            appText(R.string.recap_hours_a_day, "hours on an active day") to { q -> tenths(d.hours / d.active * q) },
            appText(R.string.recap_longest_day, "longest day, %1\$s", d.days[d.longestDay].date.brief()) to { q -> tenths(d.days[d.longestDay].activeMs / 3_600_000.0 * q) + " h" })
        RecapChapter.Value -> d.value?.let { value ->
            if (player.beat == 0) Huge(player) { tenths(value.multiple * it) + "×" }
            else Chips(player,
                appText(R.string.recap_value_plans, "for these days of your plans") to { _ -> money.brief(value.paidUsd) },
                appText(R.string.recap_value_usage, "of usage at API prices") to { q -> money.brief(value.usageUsd * q) })
        }
        RecapChapter.Type -> if (player.beat > 0) Column {
            Axis(player, appText(R.string.recap_axis_steady, "Steady"), appText(R.string.recap_axis_bursts, "Bursts"), d.burst * 1.6, 0)
            Axis(player, appText(R.string.recap_axis_many, "Many tools"), appText(R.string.recap_axis_one, "One tool"), d.tools[0].share, 1)
            Axis(player, appText(R.string.recap_axis_weekdays, "Weekdays"), appText(R.string.recap_axis_weekends, "Weekends"), d.weekendShare * 1.75, 2)
        }
        RecapChapter.Share -> Unit
    }
}
