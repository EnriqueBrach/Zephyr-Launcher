<div align="center">

<img src="docs/banner.png" width="720" alt="Zephyr Launcher">

# Zephyr Launcher

**A complete Android home screen — light, fast, and private by design.**

Grids, gestures, icon packs, widgets, and smart search in a lean, zero-dependency launcher with zero third-party libraries and zero network access.

[![GitHub release](https://img.shields.io/github/v/release/EnriqueBrach/Zephyr-Launcher)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/EnriqueBrach/Zephyr-Launcher/total)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases)
[![Stars](https://img.shields.io/github/stars/EnriqueBrach/Zephyr-Launcher)](https://github.com/EnriqueBrach/Zephyr-Launcher/stargazers)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-4E8F3A?logo=android&logoColor=white)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest)
[![APK size](https://img.shields.io/badge/APK-0.44%20MB-4E8F3A)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest)
[![Third-party libraries](https://img.shields.io/badge/third--party%20libraries-0-4E8F3A)](https://github.com/EnriqueBrach/Zephyr-Launcher)
[![No internet permission](https://img.shields.io/badge/internet%20permission-none-2A2A28)](#why-zephyr)

</div>

---

## Screenshots

| Home Screen | Settings |
| :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="270" alt="Zephyr home screen"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="270" alt="Zephyr settings"> |

---

## Why Zephyr

Modern launchers routinely trade speed and simplicity for heavy SDKs, background services, telemetry, and broad permissions. Zephyr takes the opposite approach: a full-featured Android home screen that stays compact, responsive, and self-contained.

- **Zero third-party libraries:** Lean footprint with no bloat or external SDK overhead.
- **No internet permission:** Verified across APKs with no network access requested—nothing to track and nothing to leak.
- **Local-first & account-free:** Everything stays on your device with no sign-in required, no ads, and no analytics.

> [!NOTE]
> Zephyr cannot reach the internet at all—it does not request network permission, keeping your setup and activity strictly local.

---

## Quick Start

1. Download the latest APK from [Releases](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest) (Android 8.0 / API 26 or newer).
2. Install the APK on your device.
3. Press **Home** and select **Zephyr → Always**.

No account setup, no cloud sync, and no network connection needed.

---

## Features

| Area | Capabilities |
| :--- | :--- |
| **Layout & Dock** | Grids up to **12×12**, up to **9 pages** with transition effects, resizable/stackable/overlapping widgets, a multi-page dock with optional hiding, and a layout lock to prevent accidental changes. |
| **App Drawer** | Vertical grid, list, or horizontal pages with search, tabs, folders, favorites, a frequently used row, and hidden apps—backed by background icon loading for smooth scrolling on modest hardware. |
| **Smart Search** | Typo-tolerant and initial-matching search across apps, shortcuts, settings, and contacts, plus built-in arithmetic, unit conversions, and timer/alarm creation. |
| **Gestures** | Swipe, double-tap, pinch, or two-finger swipe and rotate to launch apps or shortcuts, open notifications, toggle the flashlight, or lock the screen. |
| **Visuals & Theming** | Icon packs, themed icons, icon shapes, custom icons and labels, folder previews, launch animations, and scheduled night mode—built around flat, opaque surfaces and leaf-green accents with no glass or blur. |
| **Notification Badges** | Dot indicators, unread counts, or rich notification imagery directly on app icons. |
| **Now Page** | A dedicated view bringing together date, media/music, upcoming events, favorite contacts, and custom cards. |
| **Migration & Backups** | Import layouts, app drawer configuration, gestures, and icon shapes from Nova, Lawnchair, or Octopi, and export full backups to `zephyr-backup-*.json`. |

---

## Documentation & Links

| Resource | Description |
| :--- | :--- |
| [Releases](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest) | Latest APK builds and release notes |
| [Design Notes](DESIGN.md) | Architectural and visual design principles |
| [Changelog](CHANGELOG.md) | Version history and release details |
| [License](LICENSE) | Usage, distribution, and source terms |

---

## Credits & License

Created and maintained by **[Enrique Brach](https://github.com/EnriqueBrach)**. If Zephyr makes your home screen faster and cleaner, consider starring the repository.

Licensed under the [Zephyr Launcher License](LICENSE): you may view the code and distribute the app unmodified with attribution to Enrique Brach, while certain portions remain covered by the MIT license as noted in `LICENSE`.
