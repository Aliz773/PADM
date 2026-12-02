# PADM — Download Manager for Android

PADM is a fast, open-source download manager with a built-in browser. It ships
as a native Android app with multi-threaded downloads, queue management,
categories, ad blocking and a bilingual Persian/English interface.

The Windows desktop app lives in a separate repository:
[**Aliz773/PADM-Desktop**](https://github.com/Aliz773/PADM-Desktop).

Both apps are open source under the MIT license.

## Screenshots

| Downloads | Browser |
| --- | --- |
| ![Downloads](screenshots/01-downloads.png) | ![Browser](screenshots/02-browser-gofile.png) |

| Settings | About |
| --- | --- |
| ![Settings](screenshots/03-settings.png) | ![About](screenshots/04-about.png) |

## Download

Get the latest Android builds from the
[Releases](https://github.com/Aliz773/PADM/releases) page:

- **Universal** — works on every device
- **arm64-v8a** — 64-bit ARM phones (recommended for most devices)
- **armeabi-v7a** — 32-bit ARM phones
- **x86_64** — emulators and Chromebooks

All Android builds are signed with the same key, so they can be installed over
an older PADM version without uninstalling it.

## Features

- Multi-threaded, segmented downloads with pause/resume and byte-accurate recovery
- Real download queue with concurrency limits, priorities and automatic start
- Categories, search, filters, speed limits, clipboard link capture and Wi-Fi-only mode
- Built-in browser with tabs, bookmarks, history, tab restore and ad/tracker blocking
- Light, dark and system themes
- Persian and English UI with full RTL layout
- In-app GitHub update checker

## Open source

The complete Android source is in [`android/`](android/):

| Component | Stack |
| --- | --- |
| UI | Kotlin, Jetpack Compose |
| Storage | Room |
| Background work | WorkManager, foreground service |
| Networking | OkHttp |

## Build the Android app

Requirements: Android Studio with JDK 21 and Android SDK 37.

```powershell
cd android
.\gradlew.bat assembleDebug
```

The debug APK is written to `android\app\build\outputs\apk\debug\`. See
[`android/README.md`](android/README.md) for signing and project details.

## Desktop app

The Windows desktop app (WPF, .NET 10, WebView2) is maintained separately:

- Source and releases: [Aliz773/PADM-Desktop](https://github.com/Aliz773/PADM-Desktop)

## License

MIT — see [LICENSE](LICENSE).

## Contact

- Telegram: [@TS_PETROS313](https://t.me/TS_PETROS313)
- GitHub: [Aliz773](https://github.com/Aliz773)
