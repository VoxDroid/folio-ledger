## Summary
Describe what this pull request changes and why.

## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] UI / Swiss editorial refinement
- [ ] Documentation / CI / Security rules

## Verification Checklist
- [ ] Ran unit & feature-flow tests (`./gradlew :app:testDebugUnitTest --tests "com.example.TaxCalculatorTest" --tests "com.example.FolioFeatureFlowTest" --tests "com.example.ExampleUnitTest"`)
- [ ] Ran Android Lint (`./gradlew :app:lintDebug`)
- [ ] Built debug APK (`./gradlew :app:assembleDebug`)
- [ ] Verified no secrets, `.env` values, or signing keystores are included
- [ ] Updated `firestore.rules` / `firebase-blueprint.json` if data models changed
