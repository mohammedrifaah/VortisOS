# VortisOS

VortisOS is a Java-based Android launcher for Android 9 (API 28) and newer. It is
an application, not replacement firmware; the existing system launcher remains
available as a fallback.

## Release 0.1

- Home screen with local time, date, battery and available-storage cards.
- Application drawer showing launchable installed apps, their real icons, and
  working launch actions.
- Local application search and a five-app Dock. Long-press an app in the drawer
  or search results to pin or remove it.
- Obsidian, Quantum, Arctic and Emerald themes.
- Settings for theme, responsive grid density, icon size and icon shape.
- Launcher wallpaper selection through Android's document picker.

These features use Android framework APIs and do not require a network
connection or optional permissions. Later roadmap features are not represented
by placeholder screens in this release.

## Build

With Java 17, Gradle 8.2, and the Android SDK installed:

```sh
gradle assembleDebug
```

The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions builds this APK and
publishes it as the `VortisOS-APK` workflow artifact.