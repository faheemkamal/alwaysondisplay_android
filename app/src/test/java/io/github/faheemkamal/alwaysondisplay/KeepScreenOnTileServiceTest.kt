package io.github.faheemkamal.alwaysondisplay

import android.app.Application
import android.os.Build
import android.os.Looper
import android.service.quicksettings.Tile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 37]) // The oldest supported Android version and the target version.
class KeepScreenOnTileServiceTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val keepScreenOn = Robolectric.buildService(KeepScreenOnService::class.java)
    private val serviceName = KeepScreenOnService::class.java.name

    @After
    fun tearDown() {
        if (KeepScreenOnService.isRunning.value) keepScreenOn.destroy()
    }

    @Test
    fun tappingTile_whenOff_startsKeepingScreenOn() {
        val tileService = Robolectric.buildService(KeepScreenOnTileService::class.java).create().get()

        tileService.onClick()

        assertEquals(serviceName, shadowOf(app).nextStartedService?.component?.className)
    }

    @Test
    fun tappingTile_whenOn_turnsItOff() {
        keepScreenOn.create().startCommand(0, 1)
        val tileService = Robolectric.buildService(KeepScreenOnTileService::class.java).create().get()

        tileService.onClick()

        assertEquals(serviceName, shadowOf(app).nextStoppedService?.component?.className)
    }

    @Test
    fun tile_followsTheCurrentState_whileQuickSettingsIsOpen() {
        val tileService = Robolectric.buildService(KeepScreenOnTileService::class.java).create().get()
        tileService.onStartListening()
        idleMainLooper()
        assertTileState(tileService.qsTile, on = false)

        // Switched on somewhere else (in the app, say) while Quick Settings is open.
        keepScreenOn.create().startCommand(0, 1)
        idleMainLooper()
        assertTileState(tileService.qsTile, on = true)

        // Switched off with the notification's Turn off button.
        keepScreenOn.destroy()
        idleMainLooper()
        assertTileState(tileService.qsTile, on = false)

        tileService.onStopListening()
    }

    private fun assertTileState(tile: Tile, on: Boolean) {
        assertEquals(if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE, tile.state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val subtitle = if (on) R.string.tile_subtitle_on else R.string.tile_subtitle_off
            assertEquals(app.getString(subtitle), tile.subtitle)
        }
    }

    private fun idleMainLooper() = shadowOf(Looper.getMainLooper()).idle()
}
