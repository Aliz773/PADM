# PADM — Download Manager

PADM is a fast, open-source download manager with a built-in browser. It ships
as a native Android app and a native Windows desktop app, both with multi-threaded
downloads, queue management, categories, ad blocking and a bilingual
Persian/English interface. A Linux desktop build is planned for the same
**PADM desktop** release series.

Both the mobile and desktop apps are open source under the MIT license.

## Screenshots

### Windows desktop

| Downloads | Browser | Settings |
| --- | --- | --- |
| ![Downloads](screenshots/windows/windows-downloads.png) | ![Browser](screenshots/windows/windows-browser.png) | ![Settings](screenshots/windows/windows-settings.png) |

### Android

| Downloads | Browser |
| --- | --- |
| ![Downloads](screenshots/01-downloads.png) | ![Browser](screenshots/02-browser-gofile.png) |

| Settings | About |
| --- | --- |
| ![Settings](screenshots/03-settings.png) | ![About](screenshots/04-about.png) |

## Download

Get the latest builds from the [Releases](https://github.com/Aliz773/PADM/releases)
page.

### PADM desktop (Windows 10/11 x64)

Desktop builds are published under the **PADM desktop** release name.

- **`PADM-1.1.1-Windows-x64.exe`** — portable, self-contained single file
  (about 71 MB). No .NET installation is required.
- Requires the Microsoft Edge **WebView2 Runtime** (preinstalled on Windows 11).
- The build is not code-signed, so Windows may show a SmartScreen warning.
  Choose **More info → Run anyway** to launch it.
- Linux builds will be added to the PADM desktop release series.

### Android (mobile)

- **Universal** — works on every device
- **arm64-v8a** — 64-bit ARM phones (recommended for most devices)
- **armeabi-v7a** — 32-bit ARM phones
- **x86_64** — emulators and Chromebooks

All Android builds are signed with the same key, so they can be installed over
an older PADM version without uninstalling it.

## Features

- Multi-threaded, segmented downloads with pause/resume and byte-accurate recovery
- Real download queue with concurrency limits, priorities and automatic start
- Categories, search, filters, speed limits, clipboard link capture
- Built-in WebView2 browser with tabs, bookmarks, history, tab restore and Shields
  ad/tracker blocking
- Light, dark and system themes with native Mica and dark title bar support
- Persian and English UI with full RTL layout
- System tray, start with Windows, notifications and GitHub update checks
- Portable single-file Windows build; Android APK with in-app updater

## Open source

| Platform | Source | Stack |
| --- | --- | --- |
| Mobile | [`android/`](android/) | Kotlin, Jetpack Compose, Room, WorkManager |
| Desktop | [`windows/`](windows/) | WPF, .NET 10, WebView2 |

## Build the Android app

Requirements: Android Studio with JDK 21 and Android SDK 37.

```powershell
cd android
.\gradlew.bat assembleDebug
```

The debug APK is written to `android\app\build\outputs\apk\debug\`. See
[`android/README.md`](android/README.md) for signing and project details.

## Build the Windows app

Requirements: Windows 10 1809 or newer (x64) and the .NET 10 SDK.

```powershell
dotnet build windows\PADM.Windows.slnx -c Debug
dotnet run --project windows\src\Padm.App\Padm.App.csproj
```

Run the smoke tests (local Kestrel server, segmented download, pause/resume and
ad-blocker checks):

```powershell
dotnet run --project windows\tests\Padm.Smoke\Padm.Smoke.csproj
```

Publish the self-contained single-file executable:

```powershell
dotnet publish windows\src\Padm.App\Padm.App.csproj -p:PublishProfile=win-x64
```

The output is written to `dist\windows\PADM.exe`. The release artifact is copied
to `dist\PADM-1.1.1-Windows-x64.exe`.

### Windows project layout

| Project | Purpose |
| --- | --- |
| `windows/src/Padm.Core` | Segmented download engine, models, JSON stores, ad blocker |
| `windows/src/Padm.App` | WPF UI, WebView2 browser, themes, localization, tray, updater |
| `windows/tests/Padm.Smoke` | End-to-end engine and ad-blocker tests |

Application data is stored in `%LOCALAPPDATA%\PADM` (`settings.json`,
`downloads.json`, `browser.json` and the WebView2 profile).

## License

MIT — see [LICENSE](LICENSE).

## Contact

- Telegram: [@TS_PETROS313](https://t.me/TS_PETROS313)
- GitHub: [Aliz773](https://github.com/Aliz773)
