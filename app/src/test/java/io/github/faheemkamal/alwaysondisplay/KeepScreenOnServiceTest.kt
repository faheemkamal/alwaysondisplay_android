package io.github.faheemkamal.alwaysondisplay

import android.app.AppOpsManager
import android.app.Application
import android.app.KeyguardManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 37]) // The oldest supported Android version and the target version.
class KeepScreenOnServiceTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val controller = Robolectric.buildService(KeepScreenOnService::class.java)

    @After
    fun tearDown() {
        // The running state is shared, so don't let one test's service leak into the next.
        if (KeepScreenOnService.isRunning.value) controller.destroy()
    }

    @Test
    fun start_holdsBrightScreenWakeLock_andRunsInForeground() {
        val service = controller.create().startCommand(0, 1).get()

        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        assertTrue(wakeLock.isHeld)
        @Suppress("DEPRECATION")
        assertEquals(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, wakeLockLevel(wakeLock))
        assertTrue(KeepScreenOnService.isRunning.value)

        val notification = shadowOf(service).lastForegroundNotification
        assertNotNull(notification)
        assertEquals(
            context.getString(R.string.notification_turn_off),
            notification.actions.single().title.toString(),
        )
    }

    @Test
    fun turnOffButton_stopsService_andReleasesWakeLock() {
        val service = controller.create().startCommand(0, 1).get()
        val wakeLock = ShadowPowerManager.getLatestWakeLock()

        // Deliver exactly what the notification's Turn off button sends.
        val turnOff = shadowOf(shadowOf(service).lastForegroundNotification.actions.single().actionIntent)
            .savedIntent
        assertEquals(KeepScreenOnService::class.java.name, turnOff.component?.className)
        service.onStartCommand(turnOff, 0, 2)
        assertTrue(shadowOf(service).isStoppedBySelf)

        controller.destroy()
        assertFalse(wakeLock.isHeld)
        assertFalse(KeepScreenOnService.isRunning.value)
    }

    @Test
    fun screenOff_letsLockScreenTimeOut_untilUserUnlocks() {
        val service = controller.create().startCommand(0, 1).get()
        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        val keyguard = shadowOf(service.getSystemService(KeyguardManager::class.java))

        broadcast(Intent.ACTION_SCREEN_OFF)
        assertFalse(wakeLock.isHeld)

        // Woken up to the lock screen: stay released so it times out normally.
        keyguard.setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_ON)
        assertFalse(wakeLock.isHeld)

        // Unlocked: keep the screen on again.
        keyguard.setKeyguardLocked(false)
        broadcast(Intent.ACTION_USER_PRESENT)
        assertTrue(wakeLock.isHeld)
    }

    @Test
    fun screenOn_withoutLockScreen_keepsScreenOnAgain() {
        controller.create().startCommand(0, 1)
        val wakeLock = ShadowPowerManager.getLatestWakeLock()

        broadcast(Intent.ACTION_SCREEN_OFF)
        broadcast(Intent.ACTION_SCREEN_ON)

        assertTrue(wakeLock.isHeld)
    }

    @Test
    fun switchedOnFromLockScreen_keepsScreenOnOnlyOnceUnlocked() {
        // E.g. with the Quick Settings tile, which works on the lock screen.
        val keyguard = shadowOf(context.getSystemService(KeyguardManager::class.java))
        keyguard.setKeyguardLocked(true)

        controller.create().startCommand(0, 1)
        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        assertTrue(KeepScreenOnService.isRunning.value)
        assertFalse(wakeLock.isHeld)

        keyguard.setKeyguardLocked(false)
        broadcast(Intent.ACTION_USER_PRESENT)
        assertTrue(wakeLock.isHeld)
    }

    @Test
    fun withPermission_raisesScreenTimeout_andPutsTheUsersBack() {
        setScreenTimeout(30_000)
        allowChangingSystemSettings(true)
        controller.create().startCommand(0, 1)
        assertEquals(ScreenTimeout.NEVER, screenTimeout())

        // It follows the same rules as the wake lock: back to normal while the screen is off...
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertEquals(30_000, screenTimeout())
        // ...raised again once the phone is unlocked...
        broadcast(Intent.ACTION_USER_PRESENT)
        assertEquals(ScreenTimeout.NEVER, screenTimeout())
        // ...and the user's own timeout is back when it's switched off.
        controller.destroy()
        assertEquals(30_000, screenTimeout())
    }

    @Test
    fun withoutPermission_leavesScreenTimeoutAlone() {
        setScreenTimeout(30_000)
        allowChangingSystemSettings(false)
        controller.create().startCommand(0, 1)

        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
        assertEquals(30_000, screenTimeout())
    }

    @Test
    fun permissionGrantedWhileOn_startingAgainRaisesTimeout() {
        setScreenTimeout(30_000)
        allowChangingSystemSettings(false)
        controller.create().startCommand(0, 1)

        // What the app does when the user comes back from the settings page.
        allowChangingSystemSettings(true)
        controller.startCommand(0, 2)

        assertEquals(ScreenTimeout.NEVER, screenTimeout())
    }

    @Test
    fun usersTimeout_survivesBeingRaisedTwice() {
        // E.g. the app was closed while on, then switched on again: the saved value must stay
        // the user's own, not the raised one.
        setScreenTimeout(45_000)
        allowChangingSystemSettings(true)
        ScreenTimeout.raise(context)
        ScreenTimeout.raise(context)

        ScreenTimeout.restore(context)

        assertEquals(45_000, screenTimeout())
    }

    @Test
    fun afterStopping_screenChangesAreIgnored() {
        controller.create().startCommand(0, 1)
        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        controller.destroy()

        broadcast(Intent.ACTION_USER_PRESENT)

        assertFalse(wakeLock.isHeld)
    }

    private fun screenTimeout(): Int =
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)

    private fun setScreenTimeout(timeoutMs: Int) {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, timeoutMs)
    }

    /** Grants or denies "Modify system settings", which Android checks with an app op. */
    private fun allowChangingSystemSettings(allowed: Boolean) {
        shadowOf(context.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_WRITE_SETTINGS,
            Process.myUid(),
            context.packageName,
            if (allowed) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_ERRORED,
        )
    }

    private fun broadcast(action: String) {
        context.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** The wake lock level, without flags such as ON_AFTER_RELEASE. */
    private fun wakeLockLevel(wakeLock: PowerManager.WakeLock): Int =
        ReflectionHelpers.getField<Int>(wakeLock, "mFlags") and 0xFFFF
}
