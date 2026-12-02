# PADM Mobile (Android)

Native Android download manager with a built-in browser, written in Kotlin with
Jetpack Compose. This directory contains the complete source of the mobile app.

## Requirements

- Android Studio (latest stable) with JDK 21
- Android SDK 37 (compileSdk / targetSdk)
- Android 9 (API 28) or newer on the device

The Gradle wrapper is included, so no separate Gradle installation is needed.

## Build

```powershell
cd android
.\gradlew.bat assembleDebug
```

On macOS/Linux:

```bash
cd android
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

Android Studio needs a valid `local.properties` with the SDK location, or an
`ANDROID_HOME` environment variable. The file is intentionally not committed.

## Release signing

The current `app/build.gradle.kts` reuses the debug signing config for release
builds so that existing test installations can be updated in place. For a
production release, create your own keystore and configure a dedicated
`signingConfig`; never commit the keystore or its passwords.

## Features

- Multi-threaded segmented downloads with resume support
- Real download queue with concurrency limits and automatic start
- Pause/resume, retry, speed limit, Wi-Fi-only downloads
- Categories, search, checksums and custom User-Agent/Referer
- Built-in WebView browser with tabs, bookmarks, history and ad blocking
- Persian/English UI, light/dark theme
- SAF downloads, MediaStore support and Android 10+ scoped storage
- GitHub Releases update checker with ABI-aware APK selection

## Project layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java` | Kotlin sources (UI, download engine, browser, data layer) |
| `app/src/main/res` | Compose resources, themes, icons and strings |
| `app/src/main/assets` | Ad-blocking host list |
| `app/src/test`, `app/src/androidTest` | Unit and instrumentation tests |
| `gradle/libs.versions.toml` | Dependency version catalog |

## License

MIT — see the [repository LICENSE](../LICENSE).
