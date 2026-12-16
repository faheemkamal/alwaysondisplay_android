package io.github.faheemkamal.alwaysondisplay

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The "Keep screen on" tile in Quick Settings, the panel you get by swiping down from the top of
 * the screen. Tapping it does the same as the big button in the app.
 */
class KeepScreenOnTileService : TileService() {

    private var listeningScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        // While Quick Settings is open, keep the tile in step with the app and the notification.
        listeningScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).apply {
            launch { KeepScreenOnService.isRunning.collect { updateTile(it) } }
        }
    }

    override fun onStopListening() {
        listeningScope?.cancel()
        listeningScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (KeepScreenOnService.isRunning.value) {
            KeepScreenOnService.stop(this)
            return
        }
        try {
            KeepScreenOnService.start(this)
        } catch (e: IllegalStateException) {
            // Android didn't allow the start from here (ForegroundServiceStartNotAllowedException).
            // Open the app instead, where the big button works.
            openApp()
        }
    }

    private fun updateTile(isOn: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(if (isOn) R.string.tile_subtitle_on else R.string.tile_subtitle_off)
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            // The PendingIntent version above only exists from Android 14.
            @Suppress("DEPRECATION")
            @SuppressLint("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
