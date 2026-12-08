# VoiceBudget

Record an expense or income transaction by voice in a few seconds — no registration, no backend; your data stays on the device.

Say **"Coffee 350"** or **"Кофе 350"**, confirm the parsed amount/category, and it's saved to a local database.

## Features

- **Voice input** — Android `SpeechRecognizer`, with a confirmation step before anything is saved.
- **Offline rule-based parser** — no AI/network calls. Understands Russian and English (`Coffee 350`, `Такси 850`, `Зарплата 120000`, ...).
- **Dashboard** — income/expense for any month (prev/next, tap the month to return to today), running balance, recent transactions.
- **Transactions** — full list with category and date-range filters, edit, delete.
- **Statistics** — expense breakdown (pie chart) and income vs. expense trend (bar chart), built with [Vico](https://patrykandpatrick.com/vico/). Year-in-review card with year-over-year comparison.
- **Settings** — currency, voice recognition language (RU/EN), light/dark/system theme, CSV export/import via the system file picker (Storage Access Framework), clear all data.
- **Security** — PIN lock with brute-force protection, strong biometrics (Keystore-backed), configurable auto-lock, screenshots blocked while a PIN is set.
- **Backup** — full JSON backup/restore of wallets, transactions, goals, categories, limits and recurring payments.

## Architecture

Clean Architecture + MVVM, as required by the spec:

```
presentation/   Compose UI screens + ViewModels (one per screen)
domain/         Models, use cases, the voice-input parser — no Android dependencies
data/           Room database, repository implementations, CSV (de)serialization
di/             Hilt modules wiring data implementations to domain interfaces
```

- **Domain → Data**: `domain/repository` declares interfaces (`TransactionRepository`, `SettingsRepository`); `data/repository` implements them on top of Room / DataStore. ViewModels never see Room or DataStore types directly.
- **Parser**: `domain/parser/TransactionParser` is a pure Kotlin class — tokenizes input on Unicode letters (so it works for Cyrillic), matches against bilingual keyword dictionaries, extracts the amount with a regex, and falls back to `OTHER` when no category keyword matches. Returns a `ParseResult` (`Success`/`Failure`) rather than throwing.
- **State**: every screen's ViewModel exposes a single `StateFlow<UiState>` (loading/empty/error are explicit states or fields, not booleans scattered around).

## Tech stack

| Concern | Library | Version |
|---|---|---|
| Language | Kotlin | 2.3.21 |
| Build | AGP (built-in Kotlin compilation) | 9.2.0 |
| UI | Jetpack Compose + Material 3 | BOM 2026.06.00 |
| DI | Hilt | 2.59.2 |
| Database | Room | 2.8.4 |
| Preferences | DataStore | 1.2.1 |
| Navigation | Navigation Compose | 2.9.8 |
| Charts | Vico (compose + compose-m3) | 3.2.2 |
| Annotation processing | KSP | 2.3.9 |
| Tests | JUnit4, MockK, Turbine, kotlinx-coroutines-test | — |
| Coverage | JaCoCo | 0.8.15 |

All versions are pinned in `gradle/libs.versions.toml` (Gradle Version Catalog).

## Project structure

```
com.voicebudget
├── data
│   ├── csv          # TransactionCsv: plain Kotlin CSV (de)serializer, no Android deps
│   ├── database      # Room: TransactionEntity, TransactionDao, AppDatabase
│   └── repository    # Repository implementations + Entity<->Domain mappers
├── domain
│   ├── model          # Transaction, Category, AppSettings, ...
│   ├── parser          # TransactionParser + bilingual keyword dictionaries
│   ├── repository      # Repository interfaces
│   └── usecase          # One class per business operation
├── presentation
│   ├── dashboard, transactions, statistics, settings, voice   # Screen + ViewModel pairs
│   ├── components      # Shared composables (TransactionItem, dialogs, state views)
│   ├── navigation       # NavGraph, Routes
│   └── theme            # Material3 theme, light/dark/dynamic color
├── di                 # Hilt modules
└── utils              # formatAmount(), etc.
```

## Building

### Requirements

- JDK 17+ (Android Studio's bundled JBR is fine — point `JAVA_HOME` at it)
- Android SDK with **Platform 37** and **Build-Tools 36.0.0+** (the project targets `compileSdk = 37`; AGP 9.2 requires Build-Tools ≥ 36)
- Internet access on first build (Gradle downloads the wrapper distribution and dependencies)

### Store variants

There are two product flavors (dimension `store`), one per store, with different application ids:

| Flavor    | Application id     | Store            |
|-----------|--------------------|------------------|
| `rustore` | `com.voicebudget`  | RuStore          |
| `play`    | `com.VoiceBudget`  | Google Play      |

Every Gradle task name therefore includes the flavor: `assembleRustoreDebug`, `bundlePlayRelease`, `testRustoreDebugUnitTest`, …

### Debug build

```bash
./gradlew assembleRustoreDebug
adb install -r app/build/outputs/apk/rustore/debug/app-rustore-debug.apk
```

### Release build (signing)

Release builds are minified with R8 and signed with the key described in `local.properties`
(never committed — it is in `.gitignore`, as are `*.jks` / `keystore/`):

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
RELEASE_STORE_FILE=keystore/voicebudget-release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=voicebudget
RELEASE_KEY_PASSWORD=...
```

Then:

```bash
./gradlew bundlePlayRelease        # Google Play  -> app/build/outputs/bundle/playRelease/app-play-release.aab
./gradlew assembleRustoreRelease   # RuStore APK  -> app/build/outputs/apk/rustore/release/app-rustore-release.apk
./gradlew bundleRustoreRelease     # RuStore AAB  -> app/build/outputs/bundle/rustoreRelease/app-rustore-release.aab
```

Without the `RELEASE_*` entries the release variants are built unsigned and the stores reject them.
Keep a backup of the keystore and its passwords outside the repository: losing them means you can't
publish updates under the same application id.

Bump `versionCode` (and `versionName`) in `app/build.gradle.kts` for every store upload.

### Running tests

```bash
./gradlew testRustoreDebugUnitTest   # all JVM unit tests
./gradlew jacocoTestReport           # coverage report -> app/build/reports/jacoco/jacocoTestReport/html/index.html
```

CI (GitHub Actions, `.github/workflows/ci.yml`) runs the unit tests and builds both flavors on every push and pull request.

## Testing approach

- **Parser** (`TransactionParserTest`): both languages, spec examples and edge cases.
- **Security**: PIN brute-force policy and persistence (`PinLockoutPolicyTest`, `VerifyPinUseCaseTest`, `SecurityRepositoryImplTest`), lock screen and auto-lock timeout (`AppLockViewModelTest`, `AppLockStateTest`).
- **CSV / backup**: CSV round trips incl. multi-line fields, formula-injection guard, BOM/CRLF, limits and de-duplication (`TransactionCsv*Test`, `ImportTransactionsUseCaseTest`); full JSON backup format and validation (`BackupJsonTest`).
- **Dates**: recurring payments across New Year and month ends (`MaterializeDueRecurringTransactionsUseCaseTest`), year totals (`GetYearSummaryUseCaseTest`).
- **Repository / ViewModels**: real use cases wired to fake repositories, driven with `kotlinx-coroutines-test` + Turbine. CPU-bound analysis runs on an injected dispatcher (`@ComputeDispatcher`) so tests stay deterministic.
- Coverage is measured over `domain` + `data` + ViewModels — Compose UI is excluded from the JaCoCo gate and checked by instrumented tests and manually on an emulator.

## Notes

- **AGP 9's built-in Kotlin.** Since AGP 9.0, Kotlin compilation is built into the Android Gradle Plugin and the separate `org.jetbrains.kotlin.android` plugin is no longer applied.
- **Network.** The only network request is the public exchange-rate table (`open.er-api.com`, HTTPS only). Voice recognition uses the system recognizer; Settings → "Recognize speech on device only" keeps audio on the phone when an offline speech pack is installed.
- **Backups.** App data is excluded from Android cloud backup (see `res/xml/data_extraction_rules.xml`); use Settings → "Save full backup (JSON)" to move data between phones.
