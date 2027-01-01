package io.github.theminionooo.tokenmonitor

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import io.github.theminionooo.tokenmonitor.ui.DashboardViewModel
import io.github.theminionooo.tokenmonitor.ui.TokenMonitorApp
import io.github.theminionooo.tokenmonitor.data.network.HubTimings
import io.github.theminionooo.tokenmonitor.data.network.HubTimingStage

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(io.github.theminionooo.tokenmonitor.ui.AppLanguage.wrap(newBase))
    }

    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HubTimings.recorder.mark(HubTimingStage.ACTIVITY_CREATE)
        io.github.theminionooo.tokenmonitor.ui.AppLanguage.bind(this)
        // Older phones have no night mode, so the default bar would be white behind the white buttons of a dark theme.
        if (Build.VERSION.SDK_INT < 29) enableEdgeToEdge(navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        else enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent { TokenMonitorApp(viewModel) }
    }

    override fun onResume() {
        super.onResume()
        HubTimings.recorder.mark(HubTimingStage.ACTIVITY_RESUME)
        viewModel.onResume()
    }

    override fun onPause() {
        HubTimings.recorder.mark(HubTimingStage.ACTIVITY_PAUSE)
        viewModel.onPause()
        super.onPause()
    }
}
