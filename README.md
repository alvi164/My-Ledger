# My Ledger

My Ledger is an offline-first Android personal finance app built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt, WorkManager, and Navigation Compose.

The app stores all data locally. It has no login, server, Firebase, cloud sync, analytics, or internet requirement.

## Run

1. Install Android Studio, or use the local command-line SDK folder created at `.android-sdk`.
2. If using the local SDK, accept the Android SDK license and install the required packages:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\.android-sdk\cmdline-tools\latest\bin\sdkmanager.bat --sdk_root="$PWD\.android-sdk" --licenses
.\.android-sdk\cmdline-tools\latest\bin\sdkmanager.bat --sdk_root="$PWD\.android-sdk" "platform-tools" "platforms;android-36" "build-tools;35.0.0"
```

3. Open this folder in Android Studio, or run:

```powershell
.\gradlew.bat :app:assembleDebug
```

Unit tests:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## Included

- Dashboard with daily/monthly totals, asset/liability/net worth metrics, savings rate, charts, and quick-add actions.
- Transactions with add, edit, delete, detail, search, filtering, tags, accounts, and optional recurring templates.
- Categories, accounts/assets, liabilities, monthly budgets, reports, settings, local JSON/CSV backup and restore, PIN lock, and optional biometric unlock.
- Unit-tested finance calculations and recurring/date-range logic.
