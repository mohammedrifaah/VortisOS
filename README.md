# VortisOS

VortisOS is a Java-based Android launcher for Android 9 (API 28) and newer. It is
an application, not replacement firmware; the existing system launcher remains
available as a fallback.

## Launcher experience

- Tablet-first home screen with a large local clock and date, live battery and
  storage widgets, a translucent floating Dock, wallpaper support and restrained
  entrance transitions.
- Vortis Island expands and contracts on tap. Battery and charging information
  is available immediately; media controls, timer status and notification
  summaries appear after the user enables Notification Access in Theme Studio.
- Application Library with real installed-app icons, launch actions and local
  search. Long-press an app to pin or remove it from the Dock.
- Launcher-level gestures from the home indicator: swipe up for Home, hold for
  recently launched apps, and swipe horizontally to cycle those apps.
- Obsidian, Quantum, Arctic and Emerald Theme Studio palettes.
- Grid density, icon size and icon shape settings.
- Wallpaper selection through Android's document picker.

VortisOS preserves the Android `HOME` intent filter and remains a normal launcher
application. Android system gesture navigation is controlled by Android and may
require system-level launcher privileges. The launcher gestures above are
independent and only operate while VortisOS is receiving touch input.

## Build

With Java 17, Gradle 8.2, and the Android SDK installed:

```sh
gradle assembleDebug
```

The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions builds this APK and
publishes it as the `VortisOS-APK` workflow artifact.