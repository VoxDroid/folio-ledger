# Contributing to Folio

Thank you for helping improve **Folio**! Whether you are fixing an edge case in tax calculations, refining Archival Monograph Atelier typography, or improving accessibility, contributions are welcome.

---

## Development Setup

1. Fork this repository and clone your fork locally.
2. Open the project in Android Studio (JDK 17+ / Temurin JDK 21, Android SDK 36).
3. If testing live authentication and cloud sync, attach your own Firebase project (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`).
4. For fast domain, ViewModel, and edge-case iteration without live Firebase dependencies, use `TestLedgerRepository` (located under `app/src/test/java/com/example/data/repository/`) in `FolioFeatureFlowTest` and `FolioBreakTest`.

---

## Engineering & Design Standards

- **Kotlin & Jetpack Compose Only**: Follow MVVM + unidirectional data flow (`FolioViewModel` -> `StateFlow<UiState<FolioDashboardData>>`) and protect async write mutations with atomic `_isSaving.compareAndSet(false, true)` + `try/finally`.
- **Overflow-Safe Integer-Cent Financial Math**: Never use `Double` or `Float` for currency storage. All monetary fields are stored as `Long` cents in `TaxCalculator.kt` and `FolioModels.kt` and bounded by `TaxCalculator.MAX_MONETARY_CENTS`.
- **Archival Monograph Atelier Craft**:
  - Maintain crisp `1.dp`–`2.dp` hairline rules, cotton-rag paper spacing, bundled local fonts (`Fraunces`, `Plus Jakarta Sans`, `JetBrains Mono`), and `TabularMonoStyle` (`tnum`) for aligned financial figures.
  - Use theme tokens from `MaterialTheme.colorScheme` and `LocalFolioColors` rather than hardcoded hex colors inside Composables.
- **Accessibility & Testing Hooks**:
  - Keep interactive touch targets at least `48.dp` (`minimumInteractiveComponentSize()`).
  - Add meaningful `contentDescription` on actionable icons/images, use `Icons.AutoMirrored` for directional icons, and attach `Modifier.testTag("snake_case_name")` on primary interactive controls.
- **Zero-Trust Security**:
  - Any schema change to `TaxSettings`, `Client`, `Invoice`, `RecurringTemplate`, `TimeEntry`, `Expense`, or `TaxPayment` must update `firebase-blueprint.json`, `firestore.rules`, `FirestoreLedgerRepository.kt`, `TestLedgerRepository.kt`, and `firestore.test.js` together.
  - Never add anonymous sign-in (`signInAnonymously()`) or authentication bypass modes to `app/src/main/`.

---

## Pull Request Checklist

Before opening a pull request, verify all checks pass locally:

```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.TaxCalculatorTest" \
  --tests "com.example.FolioFeatureFlowTest" \
  --tests "com.example.FolioBreakTest" \
  --tests "com.example.ExampleUnitTest"
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

1. Keep pull requests focused on a single bug fix or feature.
2. Add or update tests in `TaxCalculatorTest.kt`, `FolioFeatureFlowTest.kt`, or `FolioBreakTest.kt` for behavioral changes.
3. Do not include keystores (`*.jks`), `.env` secrets, or personal `google-services.json` credentials in commits.
