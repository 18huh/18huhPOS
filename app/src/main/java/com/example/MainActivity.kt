package com.example

import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.example.core.persistence.OtaStateStore
import com.example.core.receiver.OtaSyncReceiver
import com.example.updater.ui.PowerOsPortalScreen
import com.example.updater.ui.PowerOsUserTheme
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val syncReceiver = OtaSyncReceiver()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialDark = OtaStateStore.isDarkThemeEnabled(applicationContext, defaultValue = true)

        // Dynamic registration for instant inter-app sync with PowerOS Dev Portal
        val syncFilter = IntentFilter(OtaSyncReceiver.ACTION_OTA_SYNC)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(syncReceiver, syncFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(syncReceiver, syncFilter)
        }

        viewModel.updateDisplayMetrics(detectDisplayRefreshRate())
        viewModel.restorePersistedState(applicationContext)
        viewModel.checkForUpdates(applicationContext)
        viewModel.startRealtimePolling(applicationContext)
        viewModel.updateLifecycleState("Created")

        setContent {
            var isDarkTheme by remember { mutableStateOf(initialDark) }

            LaunchedEffect(isDarkTheme) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDarkTheme
                    isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            PowerOsUserTheme(darkTheme = isDarkTheme) {
                PowerOsPortalScreen(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        val next = !isDarkTheme
                        isDarkTheme = next
                        OtaStateStore.saveDarkThemeEnabled(applicationContext, next)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSupportQueries(applicationContext)
        viewModel.updateLifecycleState("Resumed")
    }

    override fun onPause() {
        super.onPause()
        viewModel.updateLifecycleState("Paused")
        viewModel.saveCurrentState(applicationContext)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(syncReceiver)
        } catch (_: Exception) {}
    }

    private fun detectDisplayRefreshRate(): Float {
        return try {
            val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }
            d?.supportedModes?.maxByOrNull { it.refreshRate }?.refreshRate ?: d?.refreshRate ?: 60.0f
        } catch (_: Exception) {
            60.0f
        }
    }
}
