# Development Guidelines — Lean Android TV Launcher

## 🎯 Target Platforms & Distribution

- **First-Class Targets**: Android TV / Google TV (D-Pad navigation, low-RAM devices).

---

## 🧉 Identity & Tone

- User-facing UI copy, logs, and scripts embrace an authentic, friendly Argentine tone (_"ojo al piojo"_, _"joyita"_, _"cortala de una"_, _"más manija"_).
- Internal Kotlin code remains clean, modular, and strongly typed.
- Every file/script must have a header comment explaining what it does and how to use it.
- Every comment must be in Argentine Spanish.
- Carpincho-inspired warm amber/dark colorscheme.
- Conventional commits with title AND body in Argentine Spanish (friendly Argentine tone); never add `Co-Authored-By` or AI attribution.

---

## 🏗️ Architecture & Technical Overview

Minimalist, ad-free Android TV home launcher built with **Kotlin + Jetpack Compose**.

- **App Core** (`app/src/main/java/ar/carpincho/launcher/`):
  - `MainActivity.kt`, `HomePage.kt`, `DrawerPage.kt`: D-Pad-first app grid and favorites row.
  - `LauncherViewModel.kt`, `AppRepository.kt`, `LauncherPrefs.kt`: installed app discovery, ordering, and hidden apps persistence.
  - `WallpaperBackground.kt`, `WallhavenCache.kt`, `WeatherCache.kt`: lightweight background and weather widget overlays.
- **ADB Utilities**:
  - `deploy.sh`: builds release APK (incremental, `--force` to rebuild) and installs over ADB (USB/TCP).
  - `debloat_tv.sh`: optional ADB debloat script for Android TV bloatware.

---

## ✅ Mandatory Verification & Quality Standards

Whenever changes are made to Kotlin/Android code, **always** execute before finalizing:

1. **Unit Tests**: `./gradlew testDebugUnitTest`
2. **Build**: `./gradlew assembleDebug`
3. **Security Hygiene**: Never commit `keystore.properties` or `local.properties`.
4. **Commit**: After completing and verifying each change, create a conventional commit with both title and body in Argentine Spanish (friendly Argentine tone); never add `Co-Authored-By` or AI attribution.

### Force TDD

Whenever changes are about to be made, first create the tests, make sure they fail, and then start implementing the changes.
