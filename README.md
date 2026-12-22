# Hive Launcher

A from-scratch, Cocoon-Shell-style game launcher for Android, built with
**Kotlin + Jetpack Compose**. It replaces your home screen with a clean,
searchable grid of your installed apps and games, and is structured to grow
into a full handheld frontend (ROM library, art scraping, suspend/resume,
dual-screen support).

> **Status:** MVP. This first release is a working home launcher: it boots as
> the home app, lists installed apps, lets you search, and launches apps with a
> tap.

---

## Features (MVP)

- 🏠 Registers as the device home screen (`HOME` intent)
- 🔍 Searchable grid of installed, launchable apps
- 🎨 Dark/light Material 3 theming
- ⚡ Re-scans the app list on resume, so new installs show up immediately
- 📦 Ships as a signed, installable APK built automatically by GitHub Actions

## Download the APK

1. Go to the **Releases** page of this repository.
2. Download `app-release.apk` from the latest release.
3. On your Android device, allow "Install unknown apps" for your browser/file
   manager, then open the APK.
4. Press the Home button and choose **Hive Launcher** as your default home app.

You can also grab the latest build from any GitHub Actions run under the
**Artifacts** section.

## Build it yourself

### Option A — GitHub Actions (no local toolchain needed)

Push to `main` (builds + uploads an artifact) or push a `v*` tag (also creates
a GitHub Release). The APK is produced automatically.

### Option B — Android Studio

1. Open this folder in Android Studio.
2. Let it sync (it downloads Gradle 8.11.1 and the Android SDK components).
3. Run the `app` configuration on a device or emulator (API 26+).

### Option C — Command line

```bash
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # signed release APK (uses the committed keystore)
```

## Project structure

```
app/src/main/
├── AndroidManifest.xml          # HOME launcher registration
├── java/dev/hive/launcher/
│   ├── MainActivity.kt          # entry point
│   ├── LauncherViewModel.kt     # app list state
│   ├── data/
│   │   ├── AppInfo.kt           # app model
│   │   └── AppRepository.kt     # PackageManager scan
│   └── ui/
│       ├── LauncherScreen.kt    # home grid + search
│       └── theme/               # colors, typography, theme
└── res/                         # strings, themes, adaptive icon
```

## Roadmap

- [x] **Phase 1 — Launcher skeleton:** home grid + launch apps
- [ ] **Phase 2 — Game library:** ROM scanning (SAF), platform detection, art scraping
- [ ] **Phase 3 — Launch pipeline:** per-emulator intent handling
- [ ] **Phase 4 — Suspend/resume:** foreground tracking + fast game switching
- [ ] **Phase 5 — Dual-screen:** second-display rendering via `Presentation` API
- [ ] **Phase 6 — Theming & sound:** custom themes, navigation sounds
- [ ] **Phase 7 — Distribution:** auto-updater, crash reporting

## ⚠️ Note on the signing key

This repository contains a development signing keystore
(`keystore/hive-release.p12`) so that GitHub Actions can produce an installable
release APK out of the box. Its password is in `app/build.gradle.kts`.

- **This is fine for personal use**, but the key is effectively public.
- **Before distributing to others**, generate your own key and keep it private:

```bash
keytool -genkeypair -v -keystore hive-release.jks -alias hive \
  -keyalg RSA -keysize 2048 -validity 10000
```

Then update the `signingConfigs` block and **do not commit** the new keystore.

## License

[MIT](LICENSE)
