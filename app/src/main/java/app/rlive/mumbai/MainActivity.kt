package app.rlive.mumbai

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.navigation.RLiveNavHost
import app.rlive.mumbai.ui.theme.RLiveTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RLiveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        requestHighRefreshRateIfSupported()

        setContent {
            val prefs by viewModel.preferences.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val effective = prefs.theme.resolveEffective(systemDark)
            val isLight = effective == AppTheme.LIGHT_GLASS || effective == AppTheme.DISCORD_LIGHT

            LaunchedEffect(isLight) {
                val style = if (isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            RLiveTheme(preferences = prefs) {
                RLiveNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    private fun requestHighRefreshRateIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val bestMode = currentDisplay?.supportedModes
                ?.filter { it.physicalWidth == currentDisplay.mode.physicalWidth && it.physicalHeight == currentDisplay.mode.physicalHeight }
                ?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate >= 90f) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                window.attributes = attrs
            }
        }
    }
}
