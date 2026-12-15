# Frog Launcher

A light, fast home-screen app for the Victor GL-500 car head unit (Android 11, RK3326, 1280x720).

## What's in it
- **Home screen**: map tile, 4 buttons (Settings, Apps, Screensaver, BT Music), the pet in the middle, clock and music card on the right.
- **Pet**: the frog (awake when driving, naps when parked, dances when music plays, hops when tapped) or your Alto (4 angles, swipe to turn, tap for lights with lime fog-light beams and a wheel spin). Press and hold the pet to swap between frog and car.
- **3 colour themes**: the three dots under the pet.
- **All apps**: coloured glass tiles, big Maps tile, swipe between pages.
- **Music**: full player with waveform and an iOS-style volume pill.
- **Screensaver**: your Alto in the dark; tap the car for the lights, tap anywhere else to leave.
- **Pull-down panel**: swipe down from the top edge (or tap it). Wi-Fi, Bluetooth, hotspot, airplane, mini player, brightness and volume pills, shortcuts.

## Build the .apk
1. Install Android Studio, open this folder (`FrogLauncher`), and let it sync.
2. Build > Build App Bundle(s) / APK(s) > Build APK(s).
3. The file appears at `app/build/outputs/apk/debug/app-debug.apk`.

From a terminal with the Android SDK installed: `gradle assembleDebug`.

## Install on the head unit
- Copy the .apk to a USB stick or SD card, open it on the unit with the file manager, and install.
- Or with Wireless debugging on: `adb connect <unit-ip>:<port>` then `adb install -r app-debug.apk`.
- Press the Home button and choose **Frog Launcher**, then **Always**.

## First-run permissions (one time each)
- **Music access**: tap the music card or BT Music, then switch on "Frog Launcher music". Needed to show the song, cover art and controls.
- **Location**: allow when asked. Used only to tell driving from parked (frog mood).
- **Brightness**: the first time you drag the brightness pill, allow "Modify system settings".

## Notes
- Cover art over Bluetooth depends on the head unit's Bluetooth chip; if it doesn't arrive, the song name still shows.
- The app targets Android 9 on purpose so it can switch Wi-Fi on/off itself. It's meant to be sideloaded, not put on the Play Store.
- The pull-down panel works on the launcher's own screens. Inside other apps, Android's own pull-down still opens.
