# Security audit — Zephyr Launcher 1.0.0 (patch 8)

Reviewed on 2026-12-03 against the code at `app/src/main/java/com/launcher/zephyr/` (commit of patch 8,
`versionCode` 9), following a systematic audit pass: attack surface, permissions, IPC, data at rest,
data in transit, input handling, dependencies, secrets and logging.

## Result

**No high or critical findings.** The design keeps the attack surface unusually small for a launcher:
the app holds no INTERNET permission and contains no network code, so nothing it handles can leave the
device through it. Everything below is a verifiable observation, with pointers into the code.

## Attack surface (every exported component, justified)

| Component | Exported | Why it must be | Protection |
| --- | --- | --- | --- |
| `MainActivity` | yes | the home screen itself (`CATEGORY_HOME`/`LAUNCHER`) | nothing sensitive: it renders the launcher |
| `PinActivity` | yes | receives pin-shortcut / pin-widget requests | system-issued `PinItemRequest` only, checked with `isValid` (`PinActivity.kt`) |
| `BadgeService` | yes | notification listener | bound by the system only: `BIND_NOTIFICATION_LISTENER_SERVICE` |
| `ActionService` | yes | screen-lock / recents actions | bound by the system only: `BIND_ACCESSIBILITY_SERVICE` |
| `SettingsActivity`, `IconGridActivity` | no | internal screens | `exported="false"` |

Runtime receivers (date, profile changes) are registered `RECEIVER_NOT_EXPORTED` on Android 13+, so
other apps cannot fire them.

## Permissions

- **INTERNET: not held.** A grep for `WebView`, `addJavascriptInterface`, `HttpURLConnection`, `OkHttp`
  and `java.net` finds only URL encoding helpers for search queries — no socket, no WebView, no
  analytics, no ads. Without the permission the OS blocks any network attempt anyway.
- Optional runtime permissions (contacts, calendar, coarse location) are asked only when the user turns
  on the feature that needs them (`Settings → Permissions`).
- `WRITE_SECURE_SETTINGS` is declared but is a protected permission: only `adb` can grant it, and it
  powers one opt-in feature ("hide clock"). Documented in `PERMISSIONS.md`.
- `QUERY_ALL_PACKAGES`: not used; the manifest `queries` block keeps package visibility scoped to what
  a launcher needs (launchable apps, icon packs, widgets, stores).

## Data at rest

- `allowBackup="false"`, `fullBackupContent="false"`, and `data_extraction_rules` exclude every domain
  (`root`, `file`, `database`, `sharedpref`, `external` and their `device_*` twins) from both cloud
  backup and device-to-device transfer. Settings, layout and usage never leave the phone through the OS.
- All writes go to the app's private storage (`filesDir`, shared prefs). No `MODE_WORLD_READABLE`, no
  files in shared storage.
- Backups the user saves are explicit files via the system file picker; import reads them through the
  same picker (`contentResolver.openInputStream`, `BackupImport.kt`), with a size bound before parsing.

## Input handling

- Backups are JSON parsed with `org.json`; no XML parser is used anywhere, so there is no XXE surface.
- Imported data never constructs file paths — nothing from a backup file reaches `File()`, so a crafted
  backup cannot write outside the app's private storage.
- Layout values are clamped on read (`Choice.intOf` bounds pages, columns and sizes against their
  allowed lists), so a hand-edited or restored value can't build absurd views.
- Pin requests are honoured only through the system's `PinItemRequest` (`isValid`), not by trusting
  extras from any caller.

## Data in transit, secrets, logging

- No data in transit at all (no network stack).
- No secrets in the APK: the release keystore signs builds and is never bundled; `keystore.properties`
  lives outside the repo, and `local.properties` (machine paths) is excluded from the source archive.
- Logs carry crash reports only (`Log.e("Zephyr", …)`, the system's logcat), no user content.

## Dependencies

Runtime: the Android SDK and the Kotlin standard library only. Test-only: JUnit, org.json, kxml2.
R8 full mode with resource shrinking; `dependenciesInfo` is stripped from the APK (no encrypted
dependency metadata in the signing block), which is also what F-Droid asks of build reproducibility.

## Findings and remediations

| # | Severity | Finding | State |
| --- | --- | --- | --- |
| 1 | Info | `MainActivity` is exported | Inherent to being a home app; renders UI only |
| 2 | Low | `WRITE_SECURE_SETTINGS` declared (adb-grantable) | Kept, documented, one opt-in feature |
| 3 | Info | Crash guard writes flags in plain shared prefs | Intentional: they are the recovery mechanism, and prefs are private storage |
| 4 | Info | Boot-start flag write moved `commit()` → `apply()` (patch 8) | Performance hardening of the boot path, no security impact |
