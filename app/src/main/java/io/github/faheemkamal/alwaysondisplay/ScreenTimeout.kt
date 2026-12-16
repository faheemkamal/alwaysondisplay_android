package io.github.faheemkamal.alwaysondisplay

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit

/**
 * Keeps the screen on by raising the phone's own screen timeout (Settings > Display > Screen
 * timeout) while the feature is on, then putting the user's setting back. This works on every
 * phone, including those that ignore wake locks, but needs the "Modify system settings"
 * permission.
 *
 * The user's setting is saved (straight to disk) before it's changed, so it can still be put back
 * if the app was closed in between.
 */
object ScreenTimeout {

    /** The longest timeout Android allows (about 24 days), so in practice: never. */
    const val NEVER = Int.MAX_VALUE

    private const val PREFS = "screen_timeout"
    private const val KEY_USER_TIMEOUT = "user_timeout_ms"
    private const val FALLBACK_TIMEOUT_MS = 30_000

    /** Whether the user has let the app change system settings. */
    fun canChange(context: Context): Boolean = Settings.System.canWrite(context)

    /** Raises the screen timeout, remembering the user's own. Does nothing without permission. */
    fun raise(context: Context) {
        if (!canChange(context)) return
        val prefs = prefs(context)
        // Only the first time: raising it again (after unlocking, say) must keep the user's value.
        if (!prefs.contains(KEY_USER_TIMEOUT)) {
            val current = Settings.System.getInt(
                context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, FALLBACK_TIMEOUT_MS,
            )
            prefs.edit(commit = true) { putInt(KEY_USER_TIMEOUT, current) }
        }
        write(context, NEVER)
    }

    /** Puts the user's own screen timeout back, if the app raised it. */
    fun restore(context: Context) {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_USER_TIMEOUT)) return
        if (write(context, prefs.getInt(KEY_USER_TIMEOUT, FALLBACK_TIMEOUT_MS))) {
            prefs.edit(commit = true) { remove(KEY_USER_TIMEOUT) }
        }
    }

    private fun write(context: Context, timeoutMs: Int): Boolean =
        try {
            Settings.System.putInt(
                context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, timeoutMs,
            )
        } catch (e: SecurityException) {
            false // The permission was taken away. The saved value is kept for later.
        }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
