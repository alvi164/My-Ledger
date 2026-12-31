# My Ledger

![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-brightgreen)
![Version](https://img.shields.io/badge/version-1.1.0-blue)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

My Ledger is an offline-first Android personal finance app built with Kotlin,
Jetpack Compose, Material 3, Room, DataStore, Hilt, WorkManager, and
Navigation Compose.

All data stays on the device. There is no login, server, Firebase, cloud sync,
analytics, or internet requirement, and Android backup is disabled
(`android:allowBackup="false"`) so ledger data is not copied to cloud backups.

## Features

- Dashboard with daily/monthly totals, asset/liability/net-worth metrics,
  savings rate, charts, and quick-add actions.
- Transactions with add, edit, delete, detail, search, filtering, tags,
  accounts, receipt photos, and optional recurring templates (reconciled in
  the background by WorkManager).
- Categories, accounts/assets, liabilities, loans, monthly budgets, and
  reports.
- Multi-currency support with user-editable exchange rates.
- Local JSON backup/restore and CSV export of transactions.
- PIN lock with optional biometric unlock (see [Security](#security)).

## Screenshots

Screenshots are not committed yet. TODO: add real device screenshots under
`docs/screenshots/` (dashboard, transactions, budgets, reports) and link them
here. Please use sample data, never a real ledger.

## Architecture

Single-module (`:app`) MVVM app. UI is Compose screens backed by Hilt
ViewModels exposing `StateFlow`s; persistence is Room (ledger data) plus
DataStore Preferences (settings and the PIN hash). Pure domain logic lives
outside Android types so it is unit-testable on the JVM.

```
app/src/main/java/com/example/myledger/
├── MainActivity.kt          # Entry point, biometric prompt, lock gate
├── MyLedgerApp.kt           # Hilt application, WorkManager setup
├── core/
│   ├── design/              # Theme and shared Compose components
│   ├── security/            # PinHasher (PBKDF2) + PinLockoutPolicy
│   └── util/                # Currency, money formatting, time, tags
├── data/
│   ├── local/               # Room entities, DAOs, AppDatabase
│   ├── preferences/         # SettingsRepository (DataStore, PIN, lockout)
│   └── repository/          # LedgerRepository, BackupRepository/BackupCodec
├── di/                      # Hilt modules
├── domain/
│   ├── calculation/         # FinanceCalculator, RecurringCalculator
│   └── model/               # Shared types/enums
├── ui/                      # One package per screen (screen + ViewModel):
│                            # dashboard, transactions, assets, budgets,
│                            # reports, settings, lock, navigation
└── worker/                  # RecurringReconciliationWorker
```

Amounts are stored as integer minor units (e.g. cents) to avoid floating-point
money bugs. Recurring templates store only the next due date, so a monthly
item anchored on the 31st drifts after a short month (Jan 31 → Feb 28 →
Mar 28); this is characterised in the tests.

## Setup

Requirements:

- JDK 17 or newer (the Gradle wrapper, Gradle 9.4.1, is committed).
- Android SDK with platform `android-36` and build-tools `35.0.0` or newer.
  Android Studio will offer to install these on first sync.

Do not pin `org.gradle.java.home` in the project's `gradle.properties` — a
machine-specific JDK path breaks CI and other developers. Use `JAVA_HOME`, or
put the property in your user-level `~/.gradle/gradle.properties`.

```bash
# macOS / Linux
export JAVA_HOME=/path/to/jdk-17   # if not already set
./gradlew :app:assembleDebug
```

```powershell
# Windows (PowerShell)
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot'
.\gradlew.bat :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`.

## Testing

```bash
./gradlew :app:testDebugUnitTest   # JVM unit tests
./gradlew :app:lintDebug           # Android lint
./gradlew :app:connectedDebugAndroidTest  # instrumented tests (device/emulator)
```

Unit tests cover finance calculations, recurring-date logic (leap day, DST,
occurrence caps), PIN hashing including the legacy-hash migration, the
lockout schedule, and backup encode/decode round-trips and validation.

## Security

The app lock is a local convenience lock, not encryption: ledger data itself
is stored unencrypted in Room, protected by Android's app sandbox. Within that
model:

- **PIN hashing.** PINs are hashed with PBKDF2-HMAC-SHA256, 600,000
  iterations, a per-PIN 16-byte random salt, and a 256-bit derived key. The
  stored value is self-describing
  (`pbkdf2-sha256$v1$<iterations>$<salt>$<hash>`) so the cost can be raised
  later. Comparison is constant-time. Hashing runs off the main thread.
- **Migration.** Before 1.1.0 the PIN was a single salted SHA-256 round.
  Existing PINs still unlock the app and are transparently re-hashed with
  PBKDF2 on the first successful unlock (verify-then-rehash); no reset is
  needed.
- **Lockout.** After 5 failed PIN attempts, PIN entry locks for 30 seconds,
  doubling on each further failure up to 30 minutes. Counters are persisted
  in DataStore, so they survive process death and reboot. A successful PIN or
  biometric unlock resets them. The deadline is wall-clock based, so changing
  the device clock can shorten a wait.
- **Biometric unlock** uses `BIOMETRIC_WEAK` (fingerprint/face) and is only
  available when a PIN is set. It also clears any PIN lockout.
- **Honest limits.** A 4-digit PIN has only 10,000 possibilities; PBKDF2 makes
  offline guessing expensive but not impossible if the hash is extracted from
  a rooted/compromised device. Prefer a longer PIN (up to 12 digits) for real
  protection. Backup JSON files are **not encrypted** — store them somewhere
  safe.

## Backup and restore

Settings can export a JSON backup (schema version 2: transactions, categories,
accounts, liabilities, loans, budgets, recurring templates) and a CSV of
transactions. Restore validates the file — including its schema version —
before replacing any data, so a corrupt or unsupported file cannot wipe the
ledger. Schema v1 backups (which predate loans) still restore. The PIN and
settings are not part of the backup.

## Release builds and signing

Release builds minify code and shrink resources
(`isMinifyEnabled`/`isShrinkResources`), with keep rules for the
kotlinx.serialization backup format in `app/proguard-rules.pro`.

Signing is opt-in through environment variables, so no keystore or password
ever lives in the repository (keystore files are also git-ignored):

| Variable | Meaning |
| --- | --- |
| `MYLEDGER_KEYSTORE_PATH` | Path to the release keystore (`.jks`/`.keystore`) |
| `MYLEDGER_KEYSTORE_PASSWORD` | Keystore password |
| `MYLEDGER_KEY_ALIAS` | Key alias inside the keystore |
| `MYLEDGER_KEY_PASSWORD` | Key password |

```bash
export MYLEDGER_KEYSTORE_PATH=/secure/path/myledger-release.jks
export MYLEDGER_KEYSTORE_PASSWORD='…'
export MYLEDGER_KEY_ALIAS='…'
export MYLEDGER_KEY_PASSWORD='…'
./gradlew :app:assembleRelease   # or :app:bundleRelease for Play
```

With none of the variables set, `assembleRelease` still succeeds and produces
an unsigned artifact, which is useful for verifying shrinking. Keep the
keystore and its passwords backed up somewhere safe and outside git: losing
them means you can no longer ship updates under the same identity.

## Application ID

Both `namespace` and `applicationId` are still `com.example.myledger`. This is
deliberate for now — do not rename them casually:

- **`applicationId` is the app's identity.** Changing it makes Android treat
  the build as a *different app*: it installs side-by-side with the old one,
  existing Room/DataStore data (including the PIN) does **not** carry over,
  and a Play listing cannot be moved to a new ID. Renaming therefore strands
  installed users unless they manually export and restore a backup.
- **`namespace` is only a code/R-class package.** Renaming it (and the source
  packages) is a mechanical refactor with no effect on installs, but it is a
  large, churny diff best done on its own, not mixed into a feature change.

If a real ID (e.g. `com.<yourdomain>.myledger`) is ever adopted, plan it as a
migration: ship a version that prompts users to export a JSON backup, publish
the new ID as a new listing, have users restore the backup in the new app,
verify balances, and only then uninstall the old app. Decide before the first
Play release if possible — after that, keeping the ID forever is usually the
right call.

## Dependency updates

Dependabot is configured in `.github/dependabot.yml` for weekly Gradle and
GitHub Actions update PRs.

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE) © 2026 Syad Mehedi Hasan Alvi
