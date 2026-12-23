# Hive Launcher

A Cocoon-Shell-style game launcher for Android, built from scratch with
**Kotlin + Jetpack Compose**. It is designed for handheld gaming devices and
supports dual screens (e.g. the AYN Thor) while falling back to a single-screen
layout on regular Android devices.

> **Status:** v0.2.1 preview. The Android app implements the approved iOS-style
> launcher design. The interactive HTML prototype that we iterated on lives at
> [`design/preview.html`](design/preview.html) and opens in any browser.

---

## Features

- Boots as the device home screen (`HOME` intent)
- **Apple-OS-style ribbon wallpaper** with four presets (Aurora, Sunset, Mint,
  Graphite), optional custom image, and a slow drift animation
- **Circular icons** with three global styles:
  - **Minimal** — monochrome outline glyphs (default)
  - **Generic** — abstract outline shapes
  - **Color** — the real app icon
- **Per-app icon customization** — long-press any app icon to choose a per-app
  style or upload a custom icon
- **Dock** — compact, centered, horizontally scrollable glass dock. Long-press
  the dock background to create a folder; folder tiles show the folder name.
- **Customizable pages** — three pages (Home / Games / Tools by default) with
  configurable name and content type (Widgets, Games & emulators, Tools, All
  apps), plus search and an Edit pages editor
- **Gaming widgets** — Continue Playing, Playtime (weekly tracking) and Battery
- **Settings app** — the "Hive Settings" icon opens a settings panel with theme,
  wallpaper presets, custom wallpaper upload, icon style, app labels, dock
  visibility, glass blur, reduce motion and reset
- **Dual-screen support** — on a device with a secondary display, the touch
  control panel (pages/search/edit pages) is shown on the second display via
  Android `Presentation`; single-screen devices show that panel inline
- **Local-first** — settings are stored with SharedPreferences; uploaded icons
  and wallpapers are copied into the app's internal storage

### Known limitations

- No ROM scanning / art scraping yet
- No suspend/resume or fast game switching yet
- Playtime is tracked as the time between launching a game and returning to the
  launcher
- Minimal/generic glyph mapping is heuristic
- Dual-screen behavior has been compiled in CI but has not yet been tested on
  physical AYN Thor hardware

## Download the APK

1. Open the **Releases** page of this repository.
2. Download `app-release.apk` from the latest release.
3. On your Android device, allow "Install unknown apps" for your browser or
   file manager, then open the APK.
4. Press the Home button and select **Hive Launcher** as your default home app.

Every CI run also uploads a build under **Actions → Artifacts**.

## Build it yourself

### GitHub Actions

Push to `main` to build and upload an artifact, or push a `v*` tag to also
create a GitHub Release with the signed APK. Signing material comes from
repository secrets (see below); it is never committed.

### Android Studio

1. Open this folder in Android Studio.
2. Let it sync (Gradle 8.11.1 + Android SDK components are downloaded).
3. Run the `app` configuration on an Android 8.0+ (API 26+) device or emulator.

### Command line

```bash
./gradlew assembleDebug          # debug APK, no signing secrets needed
./gradlew assembleRelease        # requires the signing env vars below
```

### Signing

Release builds are signed in GitHub Actions from these repository secrets:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64 of the PKCS#12 release keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias (`hive`) |
| `KEY_PASSWORD` | Key password |

The workflow decodes the keystore into `keystore/hive-release.p12` on the runner
and passes `KEYSTORE_PATH` to Gradle. For local release builds, set the same
environment variables before running `./gradlew assembleRelease`. The keystore
and password are intentionally kept out of the repository.

Keep a secure backup of the keystore and password: once lost, you can no longer
sign updates with the same key.

## Project structure

```
app/src/main/
├── AndroidManifest.xml                  # HOME launcher registration
├── java/dev/hive/launcher/
│   ├── MainActivity.kt                  # entry point + dual-screen Presentation
│   ├── LauncherViewModel.kt             # state, persistence, launch/playtime
│   ├── data/
│   │   ├── AppInfo.kt                   # models + settings/page/dock types
│   │   ├── AppRepository.kt             # PackageManager scan + game detection
│   │   └── LauncherStore.kt             # SharedPreferences + image import
│   └── ui/
│       ├── LauncherScreen.kt            # wallpaper, widgets, dock, grid, panel
│       ├── Overlays.kt                  # folder/page/app editors + settings
│       └── theme/                       # colors, typography, Material theme
└── res/                                 # strings, themes, adaptive icon
design/preview.html                      # interactive HTML design prototype
```

## Roadmap

- [x] Launcher skeleton
- [x] iOS-style design port (wallpaper, icons, dock, folders, pages, widgets)
- [x] Settings, per-app icon customization, custom icon/wallpaper upload
- [x] Dual-screen control panel via `Presentation`
- [ ] ROM scanning / platform detection / art scraping
- [ ] Per-emulator launch pipeline
- [ ] Suspend/resume and fast game switching
- [ ] Auto-updater and crash reporting

## License

[MIT](LICENSE)
