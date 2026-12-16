package io.github.faheemkamal.alwaysondisplay

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the display on for as long as it runs, including after the user leaves the app.
 *
 * The usual window flag (FLAG_KEEP_SCREEN_ON) only works for the app on screen, so this
 * foreground service uses two other ways, which between them work on every phone:
 *
 * - A screen wake lock. Enough on many phones, but some makers ignore it for apps in the
 *   background.
 * - Raising the phone's own screen timeout, and putting it back afterwards ([ScreenTimeout]).
 *   That works everywhere, but needs the "Modify system settings" permission.
 *
 * Running in the foreground keeps the process alive once the app is minimised.
 */
class KeepScreenOnService : Service() {

    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var keyguardManager: KeyguardManager
    private var startedAt = 0L
    private var receiverRegistered = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                // The user turned the screen off. Let go, so that if the phone is woken by
                // accident (in a pocket, say) the lock screen times out as it normally would.
                Intent.ACTION_SCREEN_OFF -> letScreenSleep()
                // The screen came back on: keep it on, unless the lock screen is showing.
                Intent.ACTION_SCREEN_ON -> keepScreenOnIfUnlocked()
                // The user unlocked the phone: keep the screen on again.
                Intent.ACTION_USER_PRESENT -> keepScreenOn()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startedAt = System.currentTimeMillis()
        keyguardManager = getSystemService(KeyguardManager::class.java)
        // Screen wake locks are deprecated in favour of the window flag, but the flag can't keep
        // the screen on while another app is in front. This is the way to do that.
        @Suppress("DEPRECATION")
        val levelAndFlags = PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(levelAndFlags, WAKE_LOCK_TAG)
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            // These are protected broadcasts that only the system can send, so exporting is safe.
            // It's also required: USER_PRESENT comes from System UI, and a non-exported receiver
            // would never get it.
            ContextCompat.registerReceiver(
                this, screenStateReceiver, filter, ContextCompat.RECEIVER_EXPORTED,
            )
            receiverRegistered = true
        }
        // If this was switched on from the lock screen (with the Quick Settings tile), the lock
        // screen still times out as usual; the screen is kept on once the phone is unlocked.
        // Starting again while running also picks up a "Modify system settings" permission
        // granted in the meantime.
        keepScreenOnIfUnlocked()
        runningState.value = true
        // If Android ever kills the app, don't restart in the background: the button shows "off".
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runningState.value = false
        if (receiverRegistered) {
            unregisterReceiver(screenStateReceiver)
            receiverRegistered = false
        }
        letScreenSleep()
        super.onDestroy()
    }

    private fun keepScreenOn() {
        acquireWakeLock()
        ScreenTimeout.raise(this)
    }

    private fun keepScreenOnIfUnlocked() {
        if (!keyguardManager.isKeyguardLocked) keepScreenOn()
    }

    private fun letScreenSleep() {
        releaseWakeLock()
        ScreenTimeout.restore(this)
    }

    @SuppressLint("WakelockTimeout") // Held on purpose until the user switches the feature off.
    private fun acquireWakeLock() {
        if (!wakeLock.isHeld) wakeLock.acquire()
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun startForegroundWithNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val turnOff = PendingIntent.getService(
            this,
            0,
            Intent(this, KeepScreenOnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sun)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openApp)
            .addAction(R.drawable.ic_sun, getString(R.string.notification_turn_off), turnOff)
            .setOngoing(true)
            // Show how long the screen has been kept on.
            .setWhen(startedAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
    }

    companion object {
        private const val CHANNEL_ID = "keep_screen_on"
        private const val NOTIFICATION_ID = 1
        private const val WAKE_LOCK_TAG = "AlwaysOnDisplay:KeepScreenOn"
        private const val ACTION_STOP = "io.github.faheemkamal.alwaysondisplay.action.STOP"

        private val runningState = MutableStateFlow(false)

        /** Whether the screen is currently being kept on. */
        val isRunning: StateFlow<Boolean> = runningState.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, KeepScreenOnService::class.java),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepScreenOnService::class.java))
        }
    }
}
