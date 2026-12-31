package io.github.theminionooo.tokenmonitor.ui

import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.network.HubPairingQrCandidate
import io.github.theminionooo.tokenmonitor.data.network.decodeHubPairingImage
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun HubPairingQrEntry(enabled: Boolean, onConnect: (HubConnection) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importedHub by remember { mutableStateOf<HubPairingQrCandidate?>(null) }
    var invalidCode by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { image ->
        if (picking && image != null) {
            reading = true
            scope.launch {
                try {
                    importedHub = withContext(Dispatchers.IO) { decodeHubPairingImage(context.contentResolver, image) }
                    invalidCode = importedHub == null
                } finally {
                    reading = false
                }
            }
        }
        picking = false
    }
    Text(appText(R.string.pairing_qr_hint, "Does your desktop show Pair phone in its sync settings? Use its code instead of typing."),
        color = Muted, style = MaterialTheme.typography.bodySmall)
    val canChoose = enabled && !picking && !reading && importedHub == null
    HubQrCameraAction(enabled = canChoose, onRead = { candidate ->
        if (enabled && !picking && !reading && importedHub == null) {
            invalidCode = false
            importedHub = candidate
        }
    }, below = {
        if (invalidCode) Text(appText(R.string.pairing_qr_invalid, "This is not a supported Hub pairing QR. Try another code or enter the details below."),
            color = DangerText, style = MaterialTheme.typography.bodySmall)
    }) {
        SheetButton(appText(R.string.pairing_qr_pick_image, "Choose QR image"), {
            invalidCode = false
            picking = true
            pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        }, SheetButtonKind.Plain, enabled = canChoose)
    }
    importedHub?.let { hub ->
        HubPairingQrReview(hub, enabled, onDismiss = { importedHub = null }, onConnect = { connection ->
            if (importedHub === hub) {
                importedHub = null
                onConnect(connection)
            }
        })
    }
}

@Composable
internal fun HubPairingQrReview(
    hub: HubPairingQrCandidate,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConnect: (HubConnection) -> Unit,
) {
    var internetAllowed by remember(hub) { mutableStateOf(false) }
    val home = hub.homeUrl
    val explanation = when {
        home != null -> appText(R.string.pairing_qr_home, "Connect uses Tailscale, or your home Wi-Fi when Tailscale doesn't answer.")
        hub.isLocalNetwork -> appText(R.string.pairing_qr_local, "Connect allows access to this Hub on your private network.")
        hub.requiresInternetConsent -> appText(R.string.pairing_qr_internet, "Connect allows encrypted access to this Hub over the internet.")
        else -> appText(R.string.pairing_qr_tailscale, "Connect uses Tailscale to reach this Hub.")
    }
    AppSheet(appText(R.string.pairing_qr_review, "Connect to this Hub?"), onDismiss, actions = { close ->
        SheetActions {
            SheetButton(appText(R.string.ui_cancel_77dfd, "Cancel"), close, SheetButtonKind.Plain)
            SheetButton(appText(R.string.pairing_qr_connect, "Connect"), { if (enabled) hub.confirm(internetAllowed)?.let(onConnect) },
                enabled = enabled && (!hub.requiresInternetConsent || internetAllowed))
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (home != null) Text(displayLabel("Tailscale"), color = Muted, style = MaterialTheme.typography.bodySmall)
            Text(hub.baseUrl, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (home != null) {
                Text(displayLabel("Home Wi-Fi"), color = Muted, style = MaterialTheme.typography.bodySmall)
                Text(home, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(explanation, color = Muted, style = MaterialTheme.typography.bodyMedium)
            if (hub.requiresInternetConsent) Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = internetAllowed, enabled = enabled, role = Role.Switch, onValueChange = { internetAllowed = it }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(appText(R.string.ui_allow_an_internet_hub_over_https_fcbdd, "Allow an internet Hub over HTTPS"), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = internetAllowed, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}
