package io.github.faheemkamal.alwaysondisplay

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.faheemkamal.alwaysondisplay.ui.AlwaysOnDisplayTheme
import io.github.faheemkamal.alwaysondisplay.ui.KeepScreenOnScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AlwaysOnDisplayTheme {
                val isOn by KeepScreenOnService.isRunning.collectAsStateWithLifecycle()

                // On Android 13+ the notification (with its Turn off button) needs permission.
                // Keeping the screen on works either way, so start whatever the answer is.
                val requestNotificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { KeepScreenOnService.start(this@MainActivity) }

                KeepScreenOnScreen(
                    isOn = isOn,
                    onToggle = {
                        when {
                            isOn -> KeepScreenOnService.stop(this@MainActivity)
                            needsNotificationPermission() -> requestNotificationPermission.launch(
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                            else -> KeepScreenOnService.start(this@MainActivity)
                        }
                    },
                )
            }
        }
    }

    private fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
}
