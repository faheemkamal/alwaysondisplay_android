package io.github.faheemkamal.alwaysondisplay

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.faheemkamal.alwaysondisplay.ui.TOGGLE_TEST_TAG
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class MainActivityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val serviceName = KeepScreenOnService::class.java.name
    private var service: ServiceController<KeepScreenOnService>? = null

    @After
    fun tearDown() {
        if (KeepScreenOnService.isRunning.value) service?.destroy()
    }

    @Test
    fun tappingButton_startsKeepingScreenOn() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        composeRule.onNodeWithTag(TOGGLE_TEST_TAG).assertIsOff().performClick()

        assertEquals(serviceName, shadowOf(app).nextStartedService?.component?.className)
    }

    @Test
    fun withoutNotificationPermission_asksFirst_andStartsEvenIfDenied() {
        composeRule.onNodeWithTag(TOGGLE_TEST_TAG).performClick()

        val activity = composeRule.activity
        val request = shadowOf(activity).lastRequestedPermission
        assertArrayEquals(
            arrayOf(Manifest.permission.POST_NOTIFICATIONS), request.requestedPermissions,
        )
        assertNull(shadowOf(app).peekNextStartedService())

        @Suppress("DEPRECATION")
        activity.onRequestPermissionsResult(
            request.requestCode,
            request.requestedPermissions,
            intArrayOf(PackageManager.PERMISSION_DENIED),
        )

        assertEquals(serviceName, shadowOf(app).nextStartedService?.component?.className)
    }

    @Test
    fun whileOn_showsOnState_andTappingTurnsItOff() {
        service = Robolectric.buildService(KeepScreenOnService::class.java).create().startCommand(0, 1)

        composeRule.onNodeWithText(app.getString(R.string.status_on)).assertIsDisplayed()
        composeRule.onNodeWithTag(TOGGLE_TEST_TAG).assertIsOn().performClick()
        assertEquals(serviceName, shadowOf(app).nextStoppedService?.component?.className)

        service?.destroy()
        composeRule.onNodeWithText(app.getString(R.string.status_off)).assertIsDisplayed()
        composeRule.onNodeWithTag(TOGGLE_TEST_TAG).assertIsOff()
    }

    @Test
    fun whileOn_keepsThisScreenOnToo() {
        service = Robolectric.buildService(KeepScreenOnService::class.java).create().startCommand(0, 1)
        composeRule.waitForIdle()
        assertTrue(keepScreenOnFlagSet())

        service?.destroy()
        composeRule.waitForIdle()
        assertFalse(keepScreenOnFlagSet())
    }

    @Test
    fun withoutPermission_offersToOpenModifySystemSettings() {
        allowChangingSystemSettings(false)
        resumeAgain()

        composeRule.onNodeWithText(app.getString(R.string.timeout_permission_allow))
            .performScrollTo()
            .performClick()

        val opened = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, opened.action)
        assertEquals("package:${app.packageName}", opened.dataString)
    }

    @Test
    fun backFromSettingsWithPermission_hidesCard_andStartsUsingIt() {
        allowChangingSystemSettings(false)
        resumeAgain()
        service = Robolectric.buildService(KeepScreenOnService::class.java).create().startCommand(0, 1)
        composeRule.onNodeWithText(app.getString(R.string.timeout_permission_title)).assertExists()

        // The user allows it in Settings, then comes back to the app.
        allowChangingSystemSettings(true)
        resumeAgain()

        composeRule.onNodeWithText(app.getString(R.string.timeout_permission_title))
            .assertDoesNotExist()
        // The running service is started again, which makes it raise the timeout.
        assertEquals(serviceName, shadowOf(app).nextStartedService?.component?.className)
    }

    @Test
    fun openedWhileOff_putsBackATimeoutLeftRaised() {
        // The app was closed while it had the screen timeout raised.
        Settings.System.putInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
        ScreenTimeout.raise(app)
        assertEquals(ScreenTimeout.NEVER, screenTimeout())

        composeRule.activityRule.scenario.recreate()

        assertEquals(60_000, screenTimeout())
    }

    @Test
    fun offersToAddQuickSettingsTile() {
        composeRule.onNodeWithText(app.getString(R.string.add_tile))
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    @Test
    @Config(sdk = [32]) // Android 12L can't prompt to add a tile, so the app explains how instead.
    fun beforeAndroid13_explainsHowToAddTile() {
        composeRule.onNodeWithText(app.getString(R.string.add_tile_tip))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(app.getString(R.string.add_tile)).assertDoesNotExist()
    }

    private fun keepScreenOnFlagSet(): Boolean =
        composeRule.activity.window.attributes.flags and
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    private fun screenTimeout(): Int =
        Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)

    /** Grants or denies "Modify system settings", which Android checks with an app op. */
    private fun allowChangingSystemSettings(allowed: Boolean) {
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_WRITE_SETTINGS,
            Process.myUid(),
            app.packageName,
            if (allowed) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_ERRORED,
        )
    }

    /** Like coming back to the app from another screen, such as Settings. */
    private fun resumeAgain() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }
}
