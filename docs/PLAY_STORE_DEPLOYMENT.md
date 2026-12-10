# Google Play Deployment Guide

Follow this checklist before submitting **Folio** (or a customized fork) to Google Play Console.

---

## 1. Identity & Package Configuration

1. Set a unique `applicationId` in `app/build.gradle.kts` (e.g. `com.yourstudio.folio`).
2. Update `versionCode` and `versionName` in `app/build.gradle.kts` for every release.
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
   > Google Sign-In via Credential Manager (`GetSignInWithGoogleOption`) will fail on Play Store installs if Play's App Signing SHA-1 is missing from Firebase.
5. Re-download `app/google-services.json` if OAuth client entries changed.

---

## 3. Cloud Firestore Setup

1. Ensure `app/src/main/res/values/firebase_applet_config.xml` and `firebase.json` reference your production Firestore database ID.
2. Deploy security rules before shipping:
   ```bash
   firebase deploy --only firestore:rules
   ```
3. Run the rules verification suite locally:
   ```bash
   firebase emulators:exec --only firestore "node --test firestore.test.js"
   ```

---

## 4. Google Play Billing Products

In Google Play Console -> **Monetize -> Products -> Subscriptions**:

1. Create subscription ID **`folio_pro_monthly`** with an active monthly base plan.
2. Create subscription ID **`folio_pro_annual`** with an active annual base plan.
3. Add license testers in **Play Console -> Setup -> License testing** before testing checkout on Internal Testing tracks.

*(Optional hardening)*: For high-scale production apps, add server-side purchase token verification via a backend webhook / Cloud Function using the Google Play Developer API (`purchases.subscriptionsv2.get`).

---

## 5. Build Signed Release Bundle (`.aab`)

```bash
export KEYSTORE_PATH="/absolute/path/to/my-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

./gradlew :app:testDebugUnitTest --tests "com.example.TaxCalculatorTest" --tests "com.example.FolioFeatureFlowTest" --tests "com.example.ExampleUnitTest"
./gradlew :app:lintDebug
./gradlew :app:bundleRelease
```

The signed bundle is generated at `app/build/outputs/bundle/release/app-release.aab`.

---

## 6. Play Policy & Data Safety Checklist

- **Permissions**: Folio requests only `INTERNET` and `ACCESS_NETWORK_STATE`. Receipt photos use the zero-permission Android Photo Picker (`PickVisualMedia`). No storage permissions are declared.
- **Data Safety Disclosure**:
  - **Personal Info**: Email address / Name (via Google Sign-In) for account authentication and invoice studio headers.
  - **Financial Info**: User-authored invoice amounts, expenses, and tax payment notes synced to Cloud Firestore, encrypted in transit (HTTPS/TLS).
  - **Photos**: Selected receipt images remain on-device inside app-private storage (`filesDir/receipts/`) and are not uploaded to remote storage.
- **Account & Data Deletion**: Provide a privacy policy URL and deletion contact/mechanism in Play Console as required for apps supporting account creation.
