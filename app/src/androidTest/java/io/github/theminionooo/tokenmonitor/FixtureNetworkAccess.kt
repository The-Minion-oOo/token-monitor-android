package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.network.HomeNetworkApproval
import io.github.theminionooo.tokenmonitor.data.network.LocalNetworkAccess
import io.github.theminionooo.tokenmonitor.domain.HubConnection

/** Local fixture servers require the same explicit LAN permission as a home Hub. */
internal fun grantFixtureNetworkAccess() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    check(context.packageName.endsWith(".preview"))
    if (Build.VERSION.SDK_INT >= 37) {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, LocalNetworkAccess.permission)
    }
}

/** Seed a fixture profile as if its own local address had been confirmed. */
internal fun confirmedFixtureHub(context: Context, url: String, secret: String): HubConnection {
    val lan = checkNotNull(HomeNetworkApproval(context).candidate(url)) { "The emulator needs an active LAN for this fixture" }
    return HubConnection(url, secret, allowLocalNetwork = true, approvedHomeNetworks = mapOf(url to lan.fingerprint))
}
