# VortisOS

VortisOS is a Java-based Android launcher for Android 9 (API 28) and newer. It is
an application, not replacement firmware; the existing system launcher remains
available as a fallback.

## Release 0.2

- Premium tablet-first home screen with a large clock, real widgets, glass Dock,
  wallpaper support, smooth screen transitions and a minimal home indicator.
- Interactive Vortis Island that expands to show device time, battery and
  charging status.
- Application Library with real installed-app icons, launch actions and local
  search. Long-press an app to pin or remove it from the Dock.
- Launcher-level gestures: swipe up from the bottom for Home, hold for Recent
  Apps, and swipe horizontally along the bottom to switch in-session recent apps.
- Obsidian, Quantum, Arctic and Emerald Theme Studio palettes.
- Grid density, icon size and icon shape settings.
- Wallpaper selection through Android's document picker.

VortisOS preserves the Android `HOME` intent filter and remains a normal launcher
application. Android system gesture navigation is controlled by Android and may
require system-level launcher privileges; the launcher gestures above are
implemented independently at the launcher layer.

## Build

With Java 17, Gradle 8.2, and the Android SDK installed:

```sh
gradle assembleDebug
```

The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions builds this APK and
publishes it as the `VortisOS-APK` workflow artifact.