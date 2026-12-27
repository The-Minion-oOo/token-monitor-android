package io.github.theminionooo.tokenmonitor.ui.recap

import androidx.compose.ui.graphics.Color
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.layerCard
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.MIN_ACTIVE_DAYS
import io.github.theminionooo.tokenmonitor.domain.ModelNames
import io.github.theminionooo.tokenmonitor.domain.recapOffer
import io.github.theminionooo.tokenmonitor.domain.RecapRange
import io.github.theminionooo.tokenmonitor.domain.recapRanges
import io.github.theminionooo.tokenmonitor.domain.recapSources
import io.github.theminionooo.tokenmonitor.domain.usageHistory
import io.github.theminionooo.tokenmonitor.ui.Ink
import io.github.theminionooo.tokenmonitor.ui.Line
import io.github.theminionooo.tokenmonitor.ui.MutedCopy
import io.github.theminionooo.tokenmonitor.ui.Recessed
import io.github.theminionooo.tokenmonitor.ui.appText
import io.github.theminionooo.tokenmonitor.ui.currentPresentationDate
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the whole history once. Call it off the main thread. */
internal fun recapLibrary(snapshot: HubSnapshot, names: ModelNames, today: LocalDate): RecapLibrary {
    val monthly = names.history(snapshot.history.monthly)
    val days = recapSources(names.history(usageHistory(snapshot)), snapshot.history.dailyTotals, monthly)
    val ranges = recapRanges(days, monthly, today)
    return RecapLibrary(days, ranges, recapOffer(ranges, days, today), snapshot.subscriptions.entries)
}

/** Whether any year has enough days to tell a story about. */
internal fun canRecap(history: List<HistoryPoint>) = history.filter { it.tokens > 0 }.groupingBy { it.label.take(4) }.eachCount().any { it.value >= MIN_ACTIVE_DAYS }

/** The weeks in which a finished month or year is worth pointing out on Home. */
internal fun recapSeason(today: LocalDate) = today.dayOfMonth <= 7 || today.monthValue == 1 || (today.monthValue == 12 && today.dayOfMonth >= 15)

@Composable
internal fun RecapTrendsButton(onOpen: () -> Unit) = OutlinedButton(onOpen, Modifier.fillMaxWidth()) { Text(appText(R.string.recap_watch, "Watch your recap")) }

internal class RecapOffer(val range: RecapRange, val dismiss: () -> Unit)

/** Home points to a new recap until it is dismissed. Trends always has it. */
@Composable
internal fun rememberRecapOffer(snapshot: HubSnapshot, names: ModelNames): RecapOffer? {
    val today = currentPresentationDate()
    val store = LocalContext.current.getSharedPreferences("recap", Context.MODE_PRIVATE)
    var dismissed by remember { mutableStateOf(store.getString("dismissed", null)) }
    // Which recap to offer changes with the day or a longer history, not with every live update.
    val offer by produceState<RecapRange?>(null, today, snapshot.history.daily.size, snapshot.history.dailyTotals.size) {
        value = if (recapSeason(today)) withContext(Dispatchers.Default) { recapLibrary(snapshot, names, today).offer } else null
    }
    val range = offer?.takeIf { it.id != dismissed } ?: return null
    return RecapOffer(range) { store.edit { putString("dismissed", range.id) }; dismissed = range.id }
}

@Composable
internal fun RecapInvite(offer: RecapOffer, onOpen: (String) -> Unit) {
    val range = offer.range
    val flat = LocalPalette.current.depth == null
    Surface(Modifier.fillMaxWidth().layerCard(), shape = RoundedCornerShape(12.dp), color = if (flat) Recessed else Color.Transparent, border = if (flat) BorderStroke(1.dp, Line) else null) {
        Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(appText(R.string.recap_ready, "Your %1\$s recap is ready", range.longTitle()), color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(appText(R.string.recap_ready_note, "See your days, tools and models in 3D, now or any time in Trends."), color = io.github.theminionooo.tokenmonitor.ui.Muted, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.align(Alignment.End)) {
                TextButton(offer.dismiss) { Text(appText(R.string.recap_dismiss, "Not now")) }
                TextButton({ onOpen(range.id) }) { Text(appText(R.string.recap_open, "Watch")) }
            }
        }
    }
}

/** Opens Recap over the app. [rangeId] is empty when nothing was picked yet. */
@Composable
internal fun RecapHost(snapshot: HubSnapshot, names: (HubSnapshot) -> ModelNames, rangeId: String, onClose: () -> Unit) {
    val today = currentPresentationDate()
    var library by remember { mutableStateOf<RecapLibrary?>(null) }
    LaunchedEffect(Unit) { library = withContext(Dispatchers.Default) { recapLibrary(snapshot, names(snapshot), today) } }
    val ready = library ?: return
    val first = ready.ranges.firstOrNull { it.id == rangeId } ?: ready.offer ?: ready.ranges.firstOrNull()
    if (first == null) LaunchedEffect(Unit) { onClose() } else RecapScreen(ready, first, onClose)
}
