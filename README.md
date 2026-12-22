# BirrLedger

Local-first personal Ethiopian Birr (ETB) ledger built with Kotlin, Jetpack Compose, Material 3, and Room.

## Features

- **Exact ETB accounting:** All amounts are stored as whole santim (`Long`) integers with pure Kotlin math and zero floating-point rounding.
- **Accounts, categories & transactions:** Manage cash, bank, and wallet accounts, editable categories, transfers, fees, search/filters, and 3-tap quick cash entry.
- **SMS capture & Review Inbox:** Uses `RECEIVE_SMS` only (never `READ_SMS`). Unknown senders are discarded immediately; matched messages enter Review Inbox for confirmation. Also supports **Paste SMS** and user-editable SMS templates with live preview.
- **Opt-in AI SMS parsing & template drafting:** On **Unrecognised** SMS entries, tapping **Parse / Draft Template** sends only that single message to Gemini via Firebase AI Logic (with App Check) to either prefill transaction fields for confirmation or draft a reusable local template. Nothing is sent automatically.
- **Budgets & Plans:** Payday-configurable monthly budgets (day 1–31), Cash Flow charts, recurring Bills, Savings Goals, Equb rounds, and Debts with single-transaction SMS linking.
- **Reminders & backups:** Reboot-safe reminders (daily cash entry, bills/Equb/debt due dates, 80%/100% budget alerts), encrypted JSON backup (PBKDF2 + AES-256-GCM), RFC 4180 CSV export, and validated atomic restore via Android's Storage Access Framework.
- **App Lock:** Optional biometric / device PIN lock (`FragmentActivity`) with a 1-minute background timeout.

## Privacy & Permissions

- `RECEIVE_SMS` — optional detection of **new** incoming SMS from user-configured senders only. Past SMS history is never read (`READ_SMS` is not requested).
- `POST_NOTIFICATIONS` — optional review notifications and reminders (Android 13+).
- `RECEIVE_BOOT_COMPLETED` — reschedules reminders after device reboot.
- `USE_BIOMETRIC` / `USE_FINGERPRINT` — optional app lock.
- `INTERNET` / `ACCESS_NETWORK_STATE` — used solely when you explicitly tap **Parse / Draft Template** on an Unrecognised SMS. No cloud sync, no analytics, and `android:allowBackup="false"`.

## Requirements

- **JDK:** 21 (JDK 17+ supported by Gradle 9.3.1)
- **Android SDK:** `compileSdk 37`, `targetSdk 37`, `minSdk 24`
- **Gradle:** 9.3.1 (via `./gradlew`)
- **Application ID:** `com.aistudio.birrledger.kxmpzr`

## Build & Test (Debian / Linux)

```bash
# Run unit tests (pure Kotlin + Robolectric)
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

### Signed Release APK

Keep your upload keystore **outside** this repository (all `*.jks`, `*.keystore`, and `*.keystore.base64` files are gitignored).

```bash
# One-time: generate upload keystore outside the repo
keytool -genkey -v \
  -keystore "$HOME/keys/birrledger-upload.jks" \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000

# Build signed release APK
export KEYSTORE_PATH="$HOME/keys/birrledger-upload.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
./gradlew :app:assembleRelease
```

Release APK output: `app/build/outputs/apk/release/app-release.apk`.

## Security Checklist Before Pushing

- Never commit `*.jks`, `*.keystore`, `*.keystore.base64`, `keystore.properties`, or `.env`.
- Keep `.env.example` free of real secrets (Firebase AI Logic uses App Check and requires no `GEMINI_API_KEY` in the APK).
- Keep `app/schemas/` committed so Room database migrations stay reproducible.
- If you push this repository **publicly**, double-check whether you want `app/google-services.json` tracked or restricted by package name + SHA-1 + App Check in Firebase Console.

## Project Structure

- `app/src/main/java/com/example/domain/` — Pure Kotlin money math, balance/budget calculators, recurrence, SMS parser/AI JSON validator, JSON/CSV/crypto backup codec.
- `app/src/main/java/com/example/data/` — Room v1 database (13 tables), DAOs, DataStore preferences, and repositories.
- `app/src/main/java/com/example/platform/` — SMS receiver, notifications/reminders, biometric lock, Firebase App Check & AI Logic assistant.
- `app/src/main/java/com/example/ui/` — Jetpack Compose Material 3 screens, navigation, components, and `LedgerViewModel`.
- `app/src/test/java/com/example/` — JVM unit tests.
