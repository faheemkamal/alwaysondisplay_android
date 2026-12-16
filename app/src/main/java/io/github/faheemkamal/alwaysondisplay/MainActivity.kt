package io.github.faheemkamal.alwaysondisplay

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.faheemkamal.alwaysondisplay.ui.AlwaysOnDisplayTheme
import io.github.faheemkamal.alwaysondisplay.ui.KeepScreenOnScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // If the app was closed while it had the screen timeout raised, put the user's back.
        if (!KeepScreenOnService.isRunning.value) ScreenTimeout.restore(this)
        setContent {
            AlwaysOnDisplayTheme {
                val isOn by KeepScreenOnService.isRunning.collectAsStateWithLifecycle()
                var canChangeTimeout by remember { mutableStateOf(ScreenTimeout.canChange(this)) }

                // Back from Settings: if "Modify system settings" was just allowed, use it now.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    val allowed = ScreenTimeout.canChange(this@MainActivity)
                    if (allowed && !canChangeTimeout && KeepScreenOnService.isRunning.value) {
                        KeepScreenOnService.start(this@MainActivity)
                    }
                    canChangeTimeout = allowed
                }

                // While this screen is showing, keep it on with the window flag as well.
                LaunchedEffect(isOn) {
                    if (isOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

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
                    onAllowTimeoutChange = if (canChangeTimeout) {
                        null
                    } else {
                        { openModifySystemSettings() }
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

    /** Opens the system page where the user can let this app modify system settings. */
    private fun openModifySystemSettings() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.fromParts("package", packageName, null),
            ),
        )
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
