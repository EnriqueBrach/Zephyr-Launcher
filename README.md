<div align="center">

<img src="docs/icon.svg" width="112" height="112" alt="The Zephyr logo: a Z of three dark green leaves on light turquoise">

# Zephyr Launcher

**A full home screen in half a megabyte.**

Grids, gestures, icon packs, widgets and smart search — with no libraries and no internet access.

### 0.44 MB download · 0 third-party libraries · 0 network permissions

[![GitHub release](https://img.shields.io/github/v/release/EnriqueBrach/Zephyr-Launcher)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/EnriqueBrach/Zephyr-Launcher/total)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases)
[![Stars](https://img.shields.io/github/stars/EnriqueBrach/Zephyr-Launcher)](https://github.com/EnriqueBrach/Zephyr-Launcher/stargazers)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-4E8F3A?logo=android&logoColor=white)](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest)
[![No internet permission](https://img.shields.io/badge/internet%20permission-none-2A2A28)](#why-zephyr)
[![License: Zephyr License](https://img.shields.io/badge/license-Zephyr%20License-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)

</div>

## Why Zephyr

Most launchers keep growing: more megabytes, more permissions, more tracking. Zephyr goes the other way. It is a complete Android home screen — grids, drawer, gestures, widgets, smart search — in about half a megabyte, with no third-party libraries, no ads, no analytics and no internet permission. Everything runs on your device, and it needs no account.

> [!NOTE]
> Zephyr cannot reach the internet at all: the app declares no network permission, so there is nothing to track you with and nothing to leak.

## Screenshots

| Home screen | Settings |
|---|---|
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="270" alt="Zephyr home screen"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="270" alt="Zephyr settings"> |

## Get started in 30 seconds

1. Download the latest APK from [Releases](https://github.com/EnriqueBrach/Zephyr-Launcher/releases/latest) (Android 8 or newer).
2. Install it — or sideload it with `adb install zephyr-launcher.apk`.
3. Press **Home** and pick **Zephyr → Always**.

That's it. No account, no setup, no internet.

## Features

- **Your layout:** grids up to 12×12, up to 9 pages with transition effects, widgets you can resize, stack or overlap, a dock with pages of its own that you can hide, and a layout lock.
- **App drawer:** a vertical grid, a list or horizontal pages, with search, tabs, folders, favourites, a frequently used row and hidden apps. Icons are prefetched off the UI thread, so scrolling stays smooth on slow phones.
- **Smarter search:** forgives typos, matches initials, finds shortcuts, settings and contacts, does sums and unit conversions, sets timers and alarms.
- **Gestures:** swipe, double-tap, pinch, or swipe and rotate with two fingers to open apps, shortcuts, notifications, the flashlight or the screen lock.
- **Your look:** icon packs, themed icons, shapes, custom icons and labels, folder previews, app launch animations, night mode on a schedule. Flat opaque surfaces and Zephyr's leaf-green accents — no glass, no blur.
- **Notification badges:** dots, counts or the notification's own picture on app icons.
- **Now page:** date, music, upcoming events, favourite contacts and cards of your own.
- **Import and backups:** bring your home screen, app drawer, gestures and icon shape across from Nova, Lawnchair or Octopi, and back up your whole setup to a `zephyr-backup-*.json` file.
- **Private by design:** no internet permission, no ads, no analytics.

## Learn more

- [Releases](https://github.com/EnriqueBrach/Zephyr-Launcher/releases): download the latest APK
- [LEEME.md](LEEME.md): this README in Spanish
- [Design notes](DESIGN.md): the look Zephyr is built around
- [License](LICENSE)

## Credits

Created and maintained by [Enrique Brach](https://github.com/EnriqueBrach). If Zephyr makes your phone feel faster, consider starring the repo.

## License

[Zephyr Launcher License](LICENSE). You may view the code and share the app as it is, with credit to Enrique Brach, but you may not modify it. Parts of the code remain under the MIT license (see LICENSE).
