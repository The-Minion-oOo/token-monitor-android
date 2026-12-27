package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.update.ReleaseNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The notes themselves are in English, as on the release page. */
@Composable
internal fun ReleaseNotesText(notes: ReleaseNotes, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        notes.sections.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val title = releaseSectionTitle(section.title)
                if (title.isNotBlank()) Text(title, color = releaseSectionColor(section.title), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                section.items.forEach { item ->
                    Row {
                        if (item.bullet) {
                            Text("•", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(boldParts(item.text), color = Ink.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun releaseSectionTitle(title: String): String = when (title.lowercase()) {
    "added", "new" -> appText(R.string.notes_added, "Added")
    "improved", "changed" -> appText(R.string.notes_improved, "Improved")
    "fixed" -> appText(R.string.notes_fixed, "Fixed")
    // Older pages kept everything under one heading, which the version above it already says.
    "what's new", "what changed", "what's changed", "what's new on android" -> ""
    else -> title
}

@Composable
private fun releaseSectionColor(title: String) = when (title.lowercase()) {
    "added", "new" -> Success
    "fixed" -> OrangeText
    else -> Accent
}

internal fun boldParts(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { index, part ->
        if (index % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}

/** What changed in the installed version, with earlier versions below it. */
@Composable
internal fun WhatsNewDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versions by produceState<List<ReleaseNotes>?>(null) { value = withContext(Dispatchers.IO) { runCatching { ReleaseNotes.installed(context) }.getOrDefault(emptyList()) } }
    UsageDetailDialog(appText(R.string.notes_title, "What's new"), onDismiss) {
        versions?.let { ReleaseNotesList(it) }
    }
}

/** The first version is open; the others open on a tap. */
@Composable
internal fun ReleaseNotesList(versions: List<ReleaseNotes>) {
    var shown by rememberSaveable { mutableIntStateOf(10) }
    Column {
        versions.take(shown).forEachIndexed { index, notes ->
            var open by rememberSaveable(notes.tag) { mutableStateOf(index == 0) }
            val state = if (open) appText(R.string.notes_open, "Expanded") else appText(R.string.notes_closed, "Collapsed")
            if (index > 0) HorizontalDivider(color = Line)
            Row(Modifier.fillMaxWidth().clickable { open = !open }.semantics { stateDescription = state }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(notes.version, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp).rotate(rememberChevronRotation(open)))
            }
            if (open) ReleaseNotesText(notes, Modifier.padding(bottom = 14.dp))
        }
        if (versions.size > shown) TextButton(onClick = { shown += 10 }) { Text(appText(R.string.notes_earlier, "Show earlier versions"), color = Accent) }
    }
}
