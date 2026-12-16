# Always On Display

A small Android app that keeps your screen on. Tap the big button and the display won't time out, even after you switch to another app or go back to the home screen. Tap it again, or tap **Turn off** in the notification, to let the screen sleep normally.

## Using it

1. Open **Always On** and tap the sun button. On Android 13 and newer you'll be asked to allow notifications. That's for the "Screen is staying on" notification and its **Turn off** button; the app works whichever you choose.
2. Use your phone as normal. The screen stays on in every app.
3. To stop, tap the button again or tap **Turn off** in the notification.

The power button still turns the screen off. While the screen is off or showing the lock screen, the app lets it time out as usual, so a phone woken up in your pocket doesn't stay lit. As soon as you unlock, the screen is kept on again.

## Quick Settings tile

You can also switch it on and off with the **Keep screen on** tile in Quick Settings, the panel you get by swiping down from the top of the screen.

- **Android 13 and newer:** tap **Add to Quick Settings** in the app and confirm.
- **Older versions:** swipe down twice, tap the pencil (edit) button and drag the **Keep screen on** tile into place.

Long-press the tile to open the app. If you switch it on from the lock screen, the lock screen still times out as usual, and the screen stays on once you unlock.

## Installing

On your phone, download the APK from the [latest release](https://github.com/faheemkamal/alwaysondisplay_android/releases/latest) and open it. The first time, Android asks you to allow installing apps from that source.

APKs are signed with the debug key of the computer that built them, so they install without any setup. If Android refuses to install an update over the version you have, the update was built on a different computer: uninstall the old version first.

## Building

You need JDK 17 or newer (Android Studio's bundled JDK works) and the Android SDK.

```bash
./gradlew assembleRelease
```

```bash
./gradlew test
```

Or open the folder in Android Studio and press Run.

## How it works

Android's usual way to keep the screen on, `FLAG_KEEP_SCREEN_ON`, only works while the app is on screen. To keep the display on after you leave the app, the button starts a foreground service ([`KeepScreenOnService`](app/src/main/java/io/github/faheemkamal/alwaysondisplay/KeepScreenOnService.kt)) that holds a screen wake lock. Android requires a foreground service to show a notification, and that notification doubles as the off switch. The Quick Settings tile ([`KeepScreenOnTileService`](app/src/main/java/io/github/faheemkamal/alwaysondisplay/KeepScreenOnTileService.kt)) starts and stops the same service.

| Permission | Why |
| --- | --- |
| `WAKE_LOCK` | Keep the screen on |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep running after you leave the app |
| `POST_NOTIFICATIONS` | Show the notification with the Turn off button (Android 13+) |

Runs on Android 8.0 (API 26) and newer, and targets Android 17 (API 37). Written in Kotlin with Jetpack Compose and Material 3.

## Troubleshooting

Some phone makers (Xiaomi, Huawei, OnePlus, Oppo, Samsung and others) close background apps aggressively. If the screen stops staying on after a while, open **Settings > Apps > Always On Display > Battery** and choose **Unrestricted** (the wording varies between phones).
