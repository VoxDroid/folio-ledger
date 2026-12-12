# Google Play & Release Deployment Guide

Follow this checklist before distributing **Folio** (or a customized fork) via GitHub Releases or Google Play Console.

---

## 1. Identity & Package Configuration

1. Set a unique `applicationId` in `app/build.gradle.kts` (e.g., `com.yourstudio.folio`). Keep `namespace = "com.example"` unchanged unless you also relocate Kotlin source folders.
2. Increment `versionCode` and update `versionName` in `app/build.gradle.kts` for every release.
3. Verify `app_name` in `app/src/main/res/values/strings.xml` is 30 characters or fewer and free of emojis or promotional buzzwords.

---

## 2. Signing & Firebase SHA Registration

1. Generate an upload keystore (keep it outside git):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export your upload key's SHA-1 and SHA-256 fingerprints:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
3. Enroll in **Play App Signing** inside Google Play Console.
4. Register **both** your Upload Key SHA-1/SHA-256 and Google Play's **App Signing key certificate** SHA-1/SHA-256 in **Firebase Console -> Project Settings -> Your Android App**.
   > Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) will fail on Play Store installs if Play's App Signing SHA-1 is missing from Firebase.
5. Re-download `app/google-services.json` if OAuth client entries changed.

---

## 3. Cloud Firestore Setup

1. Ensure `app/src/main/res/values/firebase_applet_config.xml` and `firebase.json` reference your production Firestore database ID.
2. Deploy the zero-trust security rules before shipping:
   ```bash
   firebase deploy --only firestore:rules
   ```
3. Run the rules verification suite locally against the Firebase Emulator:
   ```bash
   firebase emulators:exec --only firestore "node --test firestore.test.js"
   ```

---

## 4. Build Signed Release APK / Play Store Bundle (`.aab`)

```bash
export KEYSTORE_PATH="/absolute/path/to/my-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

./gradlew :app:testDebugUnitTest \
  --tests "com.example.TaxCalculatorTest" \
  --tests "com.example.FolioFeatureFlowTest" \
  --tests "com.example.FolioBreakTest" \
  --tests "com.example.ExampleUnitTest"
./gradlew :app:lintDebug
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

- Signed Release APK: `app/build/outputs/apk/release/app-release.apk`
- Signed Play Store AAB: `app/build/outputs/bundle/release/app-release.aab`

---

## 5. Automated GitHub Actions Releases

`.github/workflows/android-ci.yml` builds and attaches `app-release.apk` automatically when you push a `v*` tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) or trigger `workflow_dispatch`.

Set these GitHub Actions repository secrets before tagging a production release:

| Secret | Description |
| --- | --- |
| `GOOGLE_SERVICES_JSON` | Raw JSON or base64-encoded production `app/google-services.json` |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded upload keystore (`base64 -w0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Upload key alias password |

---

## 6. Play Policy & Data Safety Checklist

- **All Features Unlocked**: Folio ships without in-app subscriptions, ads, or paywalls; no Play Billing products need to be configured.
- **Permissions**: Folio declares only `INTERNET` and `ACCESS_NETWORK_STATE`. Receipt photos use the zero-permission Android Photo Picker (`PickVisualMedia`). No broad storage permissions are declared.
- **Data Safety Disclosure**:
  - **Personal Info**: Email address and display name (via Google Sign-In) for account authentication and studio invoice headers.
  - **Financial & Work Info**: User-authored clients, invoices, recurring templates, time logs, expenses, and quarterly tax settlement notes synced to Cloud Firestore, encrypted in transit (HTTPS/TLS).
  - **Photos**: Selected receipt images remain on-device inside app-private storage (`filesDir/receipts/`) and are not uploaded to remote storage.
- **Account & Data Deletion**: Provide a privacy policy URL and deletion contact/mechanism in Play Console as required for apps supporting account creation.
