# Changelog — Zephyr Launcher

All notable changes to Zephyr Launcher, in English. Dates are in America/Caracas time.

## [1.1.1] — 2026-12-10

Three variants, one version number:

| Variant | Package | Version code | Min. Android | Target |
|---|---|---|---|---|
| Zephyr | `com.launcher.zephyr` | 12 | 8.0 (API 26) | API 36 |
| Zephyr Lite | `com.launcher.zephyr.lite` | 15 | 4.0 (API 14) | API 36 |
| Zephyr Turbo | `com.launcher.zephyr.turbo` | 14 | 8.0 (API 26) | API 36 |

No variant asks for internet permission. Verified from the three APKs.

### Zephyr 1.1.1 (code 12)

- Fixed a crash when long-pressing apps in the drawer.
- Changing a setting no longer makes the screen flicker.
- A hidden status bar now gives its space to the home screen, with no black strip on phones with a notch.
- Three-button navigation is fully transparent on the home screen.
- Long settings titles wrap instead of being cut off.
- Faster animations and smoother redraws.
- The drawer paints fully (two bounded rounds); the icon sweep with a date runs on its own thread; badges sit on top.

### Zephyr Lite 1.1.1 (code 15)

- `REQUEST_DELETE_PACKAGES`: uninstalling now responds on Android 9 and newer.
- The first drawer frame is painted fully.
- Still the old edition: it opens where the modern one no longer installs (min. Android 4.0).

### Zephyr Turbo 1.1.1 (code 14)

- Same render fixes as the main build: the first screen waits for its icons, and icon scans run off the decode thread.
- The About dialog now shows the engine that is actually running: "Rust" when the Rust core (`.so`) is active, "Kotlin" otherwise. It is a runtime check, not a fixed label.

### Not in this release

- **Permanent icon cache:** not applied. The icon cache still lives in `cacheDir` (`Icons.kt`), which Android can clear when storage runs low.
- **Issue #1 (white system navigation bar in the drawer, day theme):** the navigation bar is transparent in code, but the fix is not confirmed on a phone. Not listed as fixed.
