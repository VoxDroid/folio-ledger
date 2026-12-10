# Contributing to Folio

Thank you for helping improve **Folio**! Whether you are fixing an edge case in tax calculations, refining Swiss editorial typography, or improving accessibility, contributions are welcome.

---

## Development Setup

1. Fork this repository and clone your fork locally.
2. Open the project in Android Studio (JDK 17+, Android SDK 36).
3. If testing live authentication and cloud sync, attach your own Firebase project (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`).
4. For fast domain & ViewModel iteration without live Firebase dependencies, use `TestLedgerRepository` in unit tests (`FolioFeatureFlowTest`).

---

## Engineering & Design Standards

- **Kotlin & Jetpack Compose Only**: Follow MVVM + unidirectional data flow (`FolioViewModel` -> `StateFlow<UiState<...>>`).
- **Integer-Cent Financial Math**: Never use `Double` or `Float` for currency storage. All monetary fields are stored as `Long` cents in `TaxCalculator.kt` and `FolioModels.kt`.
- **Swiss Editorial Craft**:
  - Maintain crisp `1.dp`–`2.dp` ink rules, generous paper padding, and `TabularMonoStyle` (`tnum`) for aligned financial figures.
  - Use theme tokens from `MaterialTheme.colorScheme` and `LocalFolioColors` rather than hardcoded hex colors inside Composables.
- **Accessibility & Testing Hooks**:
  - Keep interactive touch targets at least `48.dp` (`minimumInteractiveComponentSize()`).
  - Add meaningful `contentDescription` on actionable icons/images and `Modifier.testTag("snake_case_name")` on primary interactive controls.
- **Zero-Trust Security**:
  - Any schema change to `TaxSettings`, `Invoice`, `Expense`, or `TaxPayment` must update `firebase-blueprint.json`, `firestore.rules`, `FirestoreLedgerRepository.kt`, and `firestore.test.js` together.

---

## Pull Request Checklist

Before opening a pull request, verify all checks pass locally:

```bash
./gradlew :app:testDebugUnitTest --tests "com.example.TaxCalculatorTest" --tests "com.example.FolioFeatureFlowTest" --tests "com.example.ExampleUnitTest"
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

1. Keep pull requests focused on a single bug fix or feature.
2. Add or update unit tests in `TaxCalculatorTest.kt` or `FolioFeatureFlowTest.kt` for behavioral changes.
3. Do not include keystores (`*.jks`), `.env` secrets, or personal `google-services.json` credentials in commits.
