# Folio

**Archival Monograph Atelier finance studio for independent freelancers — combining invoicing, client dossiers, live time tracking, recurring retainers, receipt vaulting, and quarterly tax reserve planning on Android.**

Folio is a native Android application built with Kotlin and Jetpack Compose. It pairs a bespoke editorial print aesthetic (cotton-rag paper, obsidian ink, deep forest plates, warm terracotta accents, `Fraunces` display serif, `Plus Jakarta Sans` UI sans, and tabular `JetBrains Mono` numerals) with real-time Cloud Firestore synchronization, Google Sign-In, and **every workflow unlocked out of the box** with zero paywalls or PDF watermarks.

---

## Interface Previews

> *Design showcase previews illustrating Folio's Archival Monograph Atelier interface across its four primary modules.*

| 01 · Ledger Overview | 02 · Invoices, Recurring & Clients | 03 · Expense & Receipt Vault | 04 · Tax Reserve Vault |
| :---: | :---: | :---: | :---: |
| ![Ledger Overview](docs/screenshots/ledger_overview.jpg) | ![Invoices Hub](docs/screenshots/invoices_hub.jpg) | ![Receipt Vault](docs/screenshots/receipt_vault.jpg) | ![Tax Vault](docs/screenshots/tax_vault.jpg) |

---

## Key Features

- **01 / Ledger Overview & Studio Chronograph**
  - Real-time **Safe-to-Spend (After Tax)** balance computed in overflow-safe integer cents (`Long`)
  - Clipped-corner deep-forest Hero Plate with offset terracotta registration shadow
  - Live **Studio Chronograph** (60-tick horizontal dial, start/pause/resume/stop, manual time log composer, and one-tap **Bill Selected Hours -> Invoice** conversion that marks logged sessions billed)
  - Architectural revenue allocation ruler bar (Safe-to-Spend vs. Tax Reserve vs. Deductible Costs)
  - Diagonal-hatched **6-Month Cashflow** chart (Collected vs. Deductible Expenses) and unified activity register

- **02 / Invoices, Recurring Retainers & Clients Hub**
  - **Invoices Register**: Search by client, invoice number, or email; filter by `ALL`, `DRAFT`, `SENT`, `PAID`, or `OVERDUE`; automatic effective-overdue detection for past-due `SENT` invoices; multi-line composer with Net 7 / Net 14 / Net 30 due terms and tax rate clamping (0–50%); one-tap **Mark Paid**, **Duplicate**, **Payment Reminder** share sheet + reminder count tracking, and clean unbranded **A4 Atelier PDF Export**
  - **Recurring Retainers**: Create `WEEKLY`, `BIWEEKLY`, `MONTHLY`, or `QUARTERLY` templates, track monthly recurring run rate, pause/resume schedules, and **Issue Now** into a numbered invoice while automatically advancing the next scheduled issue date
  - **Clients Hub**: Dedicated client directory with default hourly rates, contact details, billing history dossiers (paid, open, overdue, unbilled hours), and quick one-tap invoicing

- **03 / Expense & Receipt Vault**
  - Open-paper split-currency summary (`Deductible` vs. `Non-Deductible`), searchable ruled register, and numbered category proportion bars
  - Tactile serrated receipt voucher inspection with zero-permission **Android Photo Picker** (`PickVisualMedia`) attachments saved strictly inside app-private storage (`filesDir/receipts/`)
  - Full edit/delete lifecycle updating deductible totals and tax reserves in real time

- **04 / Tax Reserve Vault**
  - Multi-year scope selector (`TY 2026`, `TY 2025`, etc.) with strict year-bound filtering
  - Configurable effective income tax rate (0–60%) and toggleable **15.3% Self-Employment Tax** (with 50% SE tax deduction applied to taxable income)
  - Quarterly settlement modal (`Q1`–`Q4`) supporting custom payment amounts, filing memos, overpaid credit tracking, and reopening settled quarters
  - **Year-Scoped Accountant CSV Export** (RFC 4180 compliant with spreadsheet formula-injection sanitization)

- **Cloud Sync & Authentication**
  - Strict **Google Sign-In** via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` + returning-user auto sign-in); no anonymous or preview bypass modes
  - **Cloud Firestore** real-time sync across 7 user-scoped collections protected by zero-trust security rules

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Async | Kotlin, Coroutines, `StateFlow` / `SharedFlow` |
| UI & Typography | Jetpack Compose, Material 3, Adaptive `BoxWithConstraints` (Index Dock / Navigation Rail), bundled `Fraunces`, `Plus Jakarta Sans`, `JetBrains Mono` |
| Authentication | Firebase Authentication + Jetpack `CredentialManager` (Google ID) |
| Cloud Database | Cloud Firestore with zero-trust user-scoped `firestore.rules` |
| Media & Export | Android Photo Picker (`PickVisualMedia`), `Coil`, `android.graphics.pdf.PdfDocument`, `FileProvider`, RFC 4180 CSV |
| CI & Testing | GitHub Actions, JUnit 4, `kotlinx-coroutines-test` (38 unit, feature-flow & break tests), Android Lint, Node.js Firestore Rules emulator tests |

---

## Project Structure

```text
.
├── .github/workflows/
│   └── android-ci.yml                   # Automated tests, lint, debug & release APK builds + GitHub Releases
├── app/
│   ├── build.gradle.kts                 # Android Gradle Kotlin DSL config & dependencies
│   ├── proguard-rules.pro               # R8 keep rules for Firestore models & crash symbolication
│   ├── google-services.json             # Firebase client config (replace with your own for forks)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # Minimal permissions (INTERNET, ACCESS_NETWORK_STATE) & FileProvider
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt      # Entry point, strict Google auth gate, adaptive shell & modal host
│       │   │   ├── data/
│       │   │   │   ├── model/FolioModels.kt
│       │   │   │   ├── remote/FirestoreErrorHandler.kt
│       │   │   │   └── repository/
│       │   │   │       ├── LedgerRepository.kt
│       │   │   │       └── FirestoreLedgerRepository.kt
│       │   │   ├── domain/
│       │   │   │   └── TaxCalculator.kt
│       │   │   ├── export/
│       │   │   │   └── InvoicePdfExporter.kt   # A4 PDF exporter, TaxCsvExporter & ReceiptStorage
│       │   │   └── ui/
│       │   │       ├── FolioViewModel.kt
│       │   │       ├── auth/AuthScreen.kt
│       │   │       ├── components/
│       │   │       │   ├── SwissCharts.kt
│       │   │       │   └── SwissComponents.kt
│       │   │       ├── screens/
│       │   │       │   ├── LedgerOverviewScreen.kt
│       │   │       │   ├── InvoicesScreen.kt
│       │   │       │   ├── ClientsAndRecurringDialogs.kt
│       │   │       │   ├── TimeTrackerDialogs.kt
│       │   │       │   ├── ExpensesScreen.kt
│       │   │       │   └── TaxVaultScreen.kt
│       │   │       └── theme/
│       │   │           ├── Color.kt
│       │   │           ├── Theme.kt
│       │   │           └── Type.kt
│       │   └── res/
│       │       ├── font/                # fraunces.ttf, plus_jakarta_sans.ttf, jetbrains_mono.ttf
│       │       └── ...                  # Strings, adaptive icons, FileProvider paths & backup rules
│       └── test/java/com/example/
│           ├── data/repository/
│           │   └── TestLedgerRepository.kt     # Test-only in-memory repository (excluded from production APK)
│           ├── TaxCalculatorTest.kt
│           ├── FolioFeatureFlowTest.kt
│           ├── FolioBreakTest.kt               # Overflow, concurrency, injection & boundary stress tests
│           └── ExampleUnitTest.kt
├── docs/
│   ├── screenshots/                     # Showcase UI preview renders
│   ├── ARCHITECTURE.md                  # Deep dive into state, math, exports & 7-collection Firestore schema
│   └── PLAY_STORE_DEPLOYMENT.md         # Step-by-step Play Console, Firebase & CI release checklist
├── firebase-blueprint.json              # Canonical Firestore entity schema (7 entities)
├── firebase.json                        # Firestore database & local emulator config
├── firestore.rules                      # Zero-trust Firestore security rules
├── firestore.test.js                    # Automated Firestore rules tests
└── gradle/libs.versions.toml            # Version catalog
```

---

## Getting Started (Fork & Self-Host)

### Prerequisites

- **Android Studio** (Meerkat / Ladybug or newer) with **JDK 17+** (CI runs **Temurin JDK 21**)
- **Android SDK 36** (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`)
- A **Firebase project** with Authentication (**Google** provider) and **Cloud Firestore** enabled

### 1. Clone and Configure Application ID

```bash
git clone https://github.com/<your-username>/folio-ledger.git
cd folio-ledger
```

Before publishing your own build, update `applicationId` in `app/build.gradle.kts` to a unique package identifier you own (keep `namespace = "com.example"` unchanged unless you also relocate the Kotlin package directories):

```kotlin
defaultConfig {
    applicationId = "com.yourdomain.folio"
    ...
}
```

### 2. Connect Your Own Firebase Project

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Enable **Authentication -> Sign-in method -> Google**.
3. Register your Android app with your `applicationId` and add your debug and release **SHA-1 / SHA-256** certificate fingerprints.
4. Download `google-services.json` and place it at `app/google-services.json`.
5. Create a Cloud Firestore database and update `firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` and `firebase.json` (use `(default)` if using the default Firestore database).
6. Deploy the zero-trust security rules:

```bash
firebase deploy --only firestore:rules
```

### 3. Build & Run

Create or restore `debug.keystore` (if not already present) and build the debug APK:

```bash
if [ -f debug.keystore.base64 ]; then
  base64 -d debug.keystore.base64 > debug.keystore
elif [ ! -f debug.keystore ]; then
  keytool -genkeypair -v -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug, O=Android, C=US"
fi
./gradlew :app:assembleDebug
```

Build a signed release APK or Play Store App Bundle (`.aab`) using environment variables (never commit upload keystores or passwords):

```bash
export KEYSTORE_PATH="/path/to/your-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
./gradlew :app:assembleRelease   # Signed APK
./gradlew :app:bundleRelease     # Signed Play Store AAB
```

### 4. GitHub Actions CI & Releases

`.github/workflows/android-ci.yml` automatically runs unit/feature/break tests, Android Lint, debug APK builds, and signed release APK builds on every push/PR, and publishes GitHub Releases on `v*` tags or manual `workflow_dispatch`.

Configure these optional repository secrets for production CI signing and live Firebase builds:
- `GOOGLE_SERVICES_JSON` (raw JSON or base64-encoded `app/google-services.json`; CI synthesizes a build-only placeholder when absent)
- `RELEASE_KEYSTORE_BASE64` (base64-encoded upload keystore `.jks`)
- `STORE_PASSWORD` and `KEY_PASSWORD`

---

## Testing & Verification

### JVM Unit, Feature-Flow & Deep Break Tests (38 Tests)

Runs domain calculation tests (`TaxCalculatorTest`), end-to-end ViewModel lifecycle flows (`FolioFeatureFlowTest`), and overflow/concurrency/CSV-injection/boundary break tests (`FolioBreakTest`):

```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.TaxCalculatorTest" \
  --tests "com.example.FolioFeatureFlowTest" \
  --tests "com.example.FolioBreakTest" \
  --tests "com.example.ExampleUnitTest"
```

### Android Lint

```bash
./gradlew :app:lintDebug
```

### Firestore Security Rules Tests

Requires Firebase CLI and local Firestore Emulator:

```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## Documentation

- [Architecture & Data Model (`docs/ARCHITECTURE.md`)](docs/ARCHITECTURE.md)
- [Google Play & Release Deployment Guide (`docs/PLAY_STORE_DEPLOYMENT.md`)](docs/PLAY_STORE_DEPLOYMENT.md)
- [Contributing Guidelines (`CONTRIBUTING.md`)](CONTRIBUTING.md)
- [Security Policy (`SECURITY.md`)](SECURITY.md)

---

## Disclaimer

Folio's quarterly tax estimates and self-employment calculations are provided for informational planning only and do not constitute formal legal, accounting, or tax advice. Always verify filings with a qualified tax professional in your jurisdiction.

## License

Released under the [MIT License](LICENSE).
