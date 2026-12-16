package io.github.faheemkamal.alwaysondisplay

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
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
                    onAddTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        { requestAddTile() }
                    } else {
                        null
                    },
                )
            }
        }
    }

    /** Shows Android's "Add tile to Quick Settings?" prompt (Android 13 and newer). */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun requestAddTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, KeepScreenOnTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_sun),
            mainExecutor,
        ) { result ->
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
}
