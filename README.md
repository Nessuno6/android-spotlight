# Android Spotlight

An open-source, macOS Spotlight-style universal search overlay for Android built with Jetpack Compose and One UI 9 design tokens.

## Features

- **Global `Cmd + O` Keyboard Shortcut** — Trigger Spotlight over any app via an Android Accessibility Service (customizable in Settings to `Cmd + O`, `Cmd + Space`, `Alt + Space`, `Ctrl + Space`, or `Cmd + K`, plus a Quick Settings tile and Assistant trigger).
- **Full Keyboard Navigation** — `↑` / `↓` / `Tab` to navigate results, `Enter` to open/execute, `←` / `→` to adjust brightness & volume sliders, `Esc` to close.
- **Built-in Search Providers**
  - **Apps** — Instant fuzzy search & launch.
  - **Contacts** — Search by name or phone number and dial directly.
  - **Local Files** — Search Downloads, Documents, and media files via MediaStore.
  - **Calculator & Unit Converter** — Live math expressions (`(12 + 8) * 3`, `sqrt(81) + 2^3`) and unit conversions (`100 km to mi`, `72 f to c`, `5 kg to lb`, `2 gb to mb`). Press Enter to copy.
  - **Inline System Controls** — Live Brightness & Media Volume sliders, direct commands (`brightness 50`, `dim`, `max brightness`, `volume 30`, `mute`), Auto-Brightness toggle, Flashlight toggle, Wi-Fi/Bluetooth/DND shortcuts, Lock Screen, and Screenshot.
- **In-App Auto-Updater** — Automatically checks GitHub Releases every 24 hours via WorkManager, notifies when a new release is published, and downloads & installs the APK in-app.

## Setup

1. Install the latest APK from [GitHub Releases](https://github.com/Nessuno6/android-spotlight/releases/latest).
2. Open **Spotlight** and complete the Setup Checklist:
   - Enable **Spotlight Shortcut (Cmd + O)** in Android Accessibility Settings.
   - Grant **Modify System Settings** for inline brightness control.
   - Optionally grant **Contacts** and **Files** permissions for contact/file search.
3. Press **`Cmd + O`** on any connected hardware/Bluetooth keyboard to launch Spotlight anywhere.

## Building from Source

```bash
./gradlew testDebugUnitTest assembleRelease
```
