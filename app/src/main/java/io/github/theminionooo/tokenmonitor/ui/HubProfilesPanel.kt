package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.HubProfileSummary
import io.github.theminionooo.tokenmonitor.domain.HubConnection

internal class HubProfileActions(
    val add: (String, String, String, Boolean, Boolean, String) -> Unit,
    val pairQr: (HubConnection, String) -> Unit,
    val select: (String) -> Unit,
    val rename: (String, String) -> Unit,
    val remove: (String) -> Unit,
    val resetEditor: () -> Unit = {},
    val retryRead: () -> Unit = {},
    val resetUnreadable: () -> Unit = {},
)

@Composable
internal fun HubProfilesRecovery(form: ConnectionFormState, actions: HubProfileActions, canReset: Boolean) {
    var confirmReset by rememberSaveable(canReset) { mutableStateOf(false) }
    val reset = appText(R.string.hub_profiles_reset, "Reset saved Hubs")
    SettingsGroup(appText(R.string.hub_profile_title, "Saved Hubs"), collapsible = false) {
        Text(appText(R.string.hub_profiles_unreadable, "Android couldn't read your saved Hubs."), color = Ink)
        Text(appText(R.string.hub_profiles_unreadable_help, "Your usage is safe on the desktop. Try again first, or restart the phone. Resetting removes only the pairings and readings saved on this phone."), color = Muted, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = actions.retryRead, enabled = !form.saving, modifier = Modifier.fillMaxWidth()) {
            Text(appText(R.string.ui_polish_try_again, "Try again"))
        }
        if (canReset) {
            TextButton(onClick = { confirmReset = true }, enabled = !form.saving, modifier = Modifier.fillMaxWidth()) {
                Text(reset, color = DangerText)
            }
        }
        if (form.profileUpdateFailed) form.result?.let { StatusMessage(it, stale = true) }
    }
    if (canReset && confirmReset) {
        ConfirmSheet(
            title = reset,
            detail = appText(R.string.hub_profiles_reset_confirm, "This removes all saved pairings and readings from this phone. You can pair again with your Hub secret."),
            confirm = reset, danger = true,
            onConfirm = { confirmReset = false; actions.resetUnreadable() },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
internal fun HubProfilesPanel(state: HubRepositoryState, form: ConnectionFormState, actions: HubProfileActions, onAdd: (() -> Unit)?) {
    var editingId by remember { mutableStateOf<String?>(null) }
    val busy = form.saving
    SettingsGroup(appText(R.string.hub_profile_title, "Saved Hubs"), collapsible = false) {
        for (profile in state.profiles) {
            val active = profile.id == state.activeProfileId
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(profile.name.ifBlank { profile.address }, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (active) Text(appText(R.string.hub_profile_active, "Active Hub"), color = Accent, style = MaterialTheme.typography.bodySmall)
                    else if (profile.name.isNotBlank()) Text(profile.address, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!active) TextButton(onClick = { actions.select(profile.id) }, enabled = !busy) {
                    Text(appText(R.string.hub_profile_switch, "Switch"))
                }
                TextButton(onClick = { editingId = profile.id }, enabled = !busy) {
                    Text(appText(R.string.hub_profile_edit, "Edit"))
                }
            }
        }
        if (onAdd != null) OutlinedButton(onClick = onAdd, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(appText(R.string.hub_profile_add, "Add Hub"))
        }
        if (form.profileUpdateFailed) {
            Text(appText(R.string.hub_profile_error, "Could not update saved Hubs. Try again."), color = DangerText)
        }
    }
    state.profiles.firstOrNull { it.id == editingId }?.let { profile ->
        EditHubProfile(profile, onDismiss = { editingId = null }, actions = actions)
    }
}

@Composable
private fun EditHubProfile(profile: HubProfileSummary, onDismiss: () -> Unit, actions: HubProfileActions) {
    var name by remember(profile.id) { mutableStateOf(profile.name) }
    var confirmingRemoval by remember(profile.id) { mutableStateOf(false) }
    val remove = appText(R.string.hub_profile_remove, "Remove Hub")
    if (confirmingRemoval) {
        ConfirmSheet(
            title = remove,
            detail = appText(R.string.hub_profile_remove_confirm, "Remove the saved connection for %1\$s?", profile.name.ifBlank { profile.address }),
            confirm = remove, danger = true,
            onConfirm = { actions.remove(profile.id); onDismiss() },
            onDismiss = { confirmingRemoval = false },
        )
    } else AppSheet(appText(R.string.hub_profile_edit, "Edit"), onDismiss, actions = { close ->
        SheetActions {
            SheetButton(appText(R.string.ui_cancel_77dfd, "Cancel"), close, SheetButtonKind.Plain)
            SheetButton(appText(R.string.hub_profile_save, "Save"), { actions.rename(profile.id, name); onDismiss() })
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(profile.address, color = Muted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(appText(R.string.hub_profile_name, "Hub name (optional)")) })
            TextButton(onClick = { confirmingRemoval = true }) { Text(remove, color = DangerText) }
        }
    }
}
