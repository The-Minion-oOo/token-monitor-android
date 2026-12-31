package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.ui.live.sessionOwners

/** Device names by session, for the sessions whose device is known. */
internal val LocalSessionDevices = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
internal fun sessionDevice(session: SessionUsage): String? = LocalSessionDevices.current["${session.client}:${session.id}"]

internal fun sessionDeviceNames(devices: List<DeviceUsage>): Map<String, String> {
    val names = devices.associate { it.id to it.hostname.ifBlank { it.id } }
    return sessionOwners(devices).mapNotNull { (session, device) -> names[device]?.let { session to it } }.toMap()
}
