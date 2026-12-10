# Folio

**Swiss editorial freelance invoice, expense, and tax reserve vault for Android.**

Folio is a native Android application built with Kotlin and Jetpack Compose for independent freelancers, designers, engineers, and consultants. It pairs a strict Swiss broadsheet typographic aesthetic with real-time cloud synchronization, itemized PDF invoicing, receipt vaulting, multi-year quarterly tax reserve calculations, and Google Play subscription billing.

---

## Key Features

- **01 / Ledger Overview**
  - Real-time **Safe-to-Spend (After Tax)** balance computed in integer cents
  - Animated revenue allocation bar (Safe to Spend vs. Tax Reserve vs. Deductible Costs)
  - 6-month cashflow bar chart (Collected vs. Deductible Expenses)
  - Client ledger breakdown showing paid totals, open balances, and collection rates
  - Unified recent activity stream across invoices and expenses

- **02 / Client Invoices**
  - Search by client name, invoice number, or email, plus status filter tabs (`ALL`, `DRAFT`, `SENT`, `PAID`, `OVERDUE`)
  - Automatic effective-overdue flagging for past-due `SENT` invoices
  - Itemized multi-line invoice composer with Net 7 / Net 14 / Net 30 due terms and tax rate clamping (0–50%)
  - One-tap **Mark Paid** quick action and **Duplicate Invoice** into a fresh numbered draft
  - Vector **Swiss-grid PDF export** (`InvoicePdfExporter`) with share sheet integration (unbranded studio footer on Folio Pro)

- **03 / Expense & Receipt Vault**
  - Search expenses by merchant, category, or memo, plus **Deductible Only** filter and interactive category distribution bars
  - Zero-permission receipt photo attachments using the system **Android Photo Picker** (`PickVisualMedia`) stored inside app-private storage
  - Full edit/delete lifecycle updating tax deductions immediately

- **04 / Tax Reserve Vault**
  - Multi-year scope selector (`TY 2026`, `TY 2025`, etc.)
  - Configurable income tax rate (0–60%) and toggleable **15.3% Self-Employment Tax** (with 50% SE tax deduction applied to taxable income)
  - Custom quarterly settlement modal supporting exact payment amounts, filing confirmation memos, overpaid credit tracking, and reopening settled quarters
  - Pro-gated **Year-Scoped Accountant CSV Export** with formula-injection sanitization

- **Monetization & Cloud Sync**
  - **Google Sign-In** via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` + returning-user auto sign-in)
  - **Cloud Firestore** real-time sync isolated per authenticated user under zero-trust security rules
  - **Google Play Billing** integration (`folio_pro_monthly` and `folio_pro_annual`) with purchase acknowledgment and restore support (Free tier: up to 3 invoices and 10 expenses)

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Async | Kotlin, Coroutines, StateFlow / SharedFlow |
| UI & Navigation | Jetpack Compose, Material 3, Adaptive `BoxWithConstraints` (`Compact` bottom index bar / `Medium`+ Swiss navigation rail) |
| Authentication | Firebase Authentication + Jetpack `CredentialManager` (Google ID) |
| Cloud Database | Cloud Firestore with strict user-scoped `firestore.rules` |
| Billing | Google Play Billing Library (`billing-ktx`) |
| Media & Export | Android Photo Picker, `Coil`, `android.graphics.pdf.PdfDocument`, `FileProvider`, RFC 4180 CSV |
| Testing | JUnit 4, `kotlinx-coroutines-test`, Node.js Firestore Rules emulator suite |

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts                 # Android Gradle Kotlin DSL config & dependencies
│   ├── proguard-rules.pro               # R8 keep rules for Firestore models & Play Billing
│   ├── google-services.json             # Firebase client config (replace with your own for forks)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # Permissions (INTERNET, ACCESS_NETWORK_STATE) & FileProvider
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt      # App entry point, auth routing, adaptive shell & modal host
│       │   │   ├── billing/
│       │   │   │   └── PlayBillingManager.kt
│       │   │   ├── data/
│       │   │   │   ├── model/FolioModels.kt
│       │   │   │   ├── remote/FirestoreErrorHandler.kt
│       │   │   │   └── repository/
│       │   │   │       ├── LedgerRepository.kt
│       │   │   │       ├── FirestoreLedgerRepository.kt
│       │   │   │       └── TestLedgerRepository.kt
│       │   │   ├── domain/
│       │   │   │   └── TaxCalculator.kt
│       │   │   ├── export/
│       │   │   │   └── InvoicePdfExporter.kt
│       │   │   └── ui/
│       │   │       ├── FolioViewModel.kt
│       │       │       ├── auth/AuthScreen.kt
│       │       │       ├── components/
│       │       │       │   ├── SwissCharts.kt
│       │       │       │   └── SwissComponents.kt
│       │       │       ├── screens/
│       │       │       │   ├── LedgerOverviewScreen.kt
│       │       │       │   ├── InvoicesScreen.kt
│       │       │       │   ├── ExpensesScreen.kt
│       │       │       │   └── TaxVaultScreen.kt
│       │       │       └── theme/
│       │   │           ├── Color.kt
│       │   │           ├── Theme.kt
│       │   │           └── Type.kt
│       │   └── res/                     # Strings, adaptive icons, XML file paths & backup rules
│       └── test/java/com/example/
│           ├── TaxCalculatorTest.kt
│           ├── FolioFeatureFlowTest.kt
│           └── ExampleUnitTest.kt
├── docs/
│   ├── ARCHITECTURE.md                  # Deep dive into state, math, export, & Firestore schema
│   └── PLAY_STORE_DEPLOYMENT.md         # Step-by-step Play Console & Firebase production checklist
├── firebase-blueprint.json              # Canonical Firestore entity schema
├── firebase.json                        # Firestore database & local emulator config
├── firestore.rules                      # Zero-trust Firestore security rules
├── firestore.test.js                    # Automated Firestore rules tests
└── gradle/libs.versions.toml            # Version catalog
```

---

## Getting Started (Fork & Self-Host)

### Prerequisites

- **Android Studio** (Meerkat / Ladybug or newer) with JDK 17+
- **Android SDK 36** (`minSdk = 24`, `targetSdk = 36`)
- A **Firebase project** with Authentication (Google provider) and Cloud Firestore enabled
- *(Optional for billing)* A **Google Play Developer** account

### 1. Clone and Configure Application ID

```bash
git clone https://github.com/<your-username>/folio.git
cd folio
```

Before publishing your own build, change `applicationId` in `app/build.gradle.kts` to a unique package identifier you own (keep `namespace = "com.example"` unchanged unless you also move Kotlin source folders):

```kotlin
defaultConfig {
    applicationId = "com.yourdomain.folio"
    ...
}
```

### 2. Connect Your Own Firebase Project

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Enable **Authentication -> Sign-in method -> Google** and copy your Web client ID if needed.
3. Register your Android app with your `applicationId` and add your debug and release **SHA-1 / SHA-256** certificate fingerprints.
4. Download the new `google-services.json` and place it at `app/google-services.json`.
5. Create a Cloud Firestore database and update `firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` and `firebase.json` (set to `(default)` if using the default Firestore database).
6. Deploy the zero-trust security rules:

```bash
firebase deploy --only firestore:rules
```

### 3. Configure Google Play Subscriptions

In Google Play Console under **Monetize -> Subscriptions**, create two subscription products matching `PlayBillingManager.kt`:

- `folio_pro_monthly`
- `folio_pro_annual`

Attach base plans and activate both products. Without active Play Console products on a licensed test track, the paywall displays a fallback status message when checkout is tapped.

### 4. Build & Run

Restore the shared debug keystore (if not present) and build the debug APK:

```bash
base64 -d debug.keystore.base64 > debug.keystore
./gradlew :app:assembleDebug
```

Build a signed release APK/AAB using environment variables (never commit keystores or passwords):

```bash
export KEYSTORE_PATH="/path/to/your-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
./gradlew :app:bundleRelease
```

---

## Testing & Verification

### JVM Unit & Feature-Flow Tests

Runs all domain calculation tests (`TaxCalculatorTest`, CSV filtering, overdue/client math) and ViewModel flow tests (`FolioFeatureFlowTest`, backed by `TestLedgerRepository`):

```bash
./gradlew :app:testDebugUnitTest --tests "com.example.TaxCalculatorTest" --tests "com.example.FolioFeatureFlowTest" --tests "com.example.ExampleUnitTest"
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
- [Google Play Deployment Guide (`docs/PLAY_STORE_DEPLOYMENT.md`)](docs/PLAY_STORE_DEPLOYMENT.md)
- [Contributing Guidelines (`CONTRIBUTING.md`)](CONTRIBUTING.md)
- [Security Policy (`SECURITY.md`)](SECURITY.md)

---

## Disclaimer

Folio's quarterly tax estimates and self-employment calculations are provided for informational planning only and do not constitute formal legal, accounting, or tax advice. Always verify filings with a qualified tax professional in your jurisdiction.

## License

Released under the [MIT License](LICENSE).
