# Finance Tracker – Setup, Run, Test & Troubleshoot

Kotlin · Jetpack Compose (Material 3) · MVVM + Repository · Firebase Auth / Firestore / Cloud Functions / Hosting

> **Build status:** The code was written to compile against the versions in `build.gradle.kts`, but it was not
> built in an Android toolchain while authoring. Expect to accept a version bump or fix a small import on first sync.

## 0. Which plan do I need?

| Feature | Spark (free) | Blaze (pay-as-you-go) |
|---|---|---|
| Email/password sign-in, sign-up | ✅ | ✅ |
| Firestore (transactions, categories, budgets, offline cache) | ✅ (daily free quota, e.g. 50K reads / 20K writes) | ✅ |
| Dashboard, charts, budgets, local notifications, CSV export, dark mode | ✅ (all on-device) | ✅ |
| Password reset via **emailed link** (`sendPasswordResetEmail`) | ✅ | ✅ |
| **OTP password reset** (Cloud Function) | ❌ | ✅ **PAID PLAN REQUIRED** |
| **Monthly report email** (scheduled + manual button) | ❌ | ✅ **PAID PLAN REQUIRED** |
| Trigger Email extension (sends the OTP / report emails) | ❌ | ✅ **PAID PLAN REQUIRED** |
| Cloud Scheduler job | ❌ | ✅ (first 3 jobs per billing account are free; confirm current pricing) |
| Hosting landing page | ✅ | ✅ |

Blaze still has a monthly free tier for Cloud Functions, so a personal app normally costs ~nothing, but it needs a
billing account (card). Set a **budget alert** in Google Cloud Console → Billing. Always confirm current limits at
<https://firebase.google.com/pricing>.

**Free-tier alternative:** skip Cloud Functions. On the Forgot Password screen use **"Email me a reset link instead"**
(already implemented; calls `FirebaseAuth.sendPasswordResetEmail`). The manual report button simply shows an error
until functions are deployed. Everything else works on Spark.

**OTP vs reset link trade-off**

| | OTP (Cloud Function) | Firebase reset link |
|---|---|---|
| Cost | Needs Blaze + email provider | Free |
| UX | Stays inside the app | Opens a web page, then back to app |
| Control | You own limits, expiry (10 min), attempts (5), email template | Firebase-managed, template editable in console |
| Risk | You own the security of the code (reviewed in §7) | Battle-tested by Google |
| Email deliverability | You configure SMTP/SendGrid, SPF/DKIM | Firebase sender (may hit spam) |

## 1. Project structure

```
FinanceTracker/
├── settings.gradle.kts, build.gradle.kts, gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── firebase.json, firestore.rules
├── public/index.html                      (optional Hosting page)
├── functions/ (package.json, index.js)    (OTP + monthly report)
└── app/
    ├── build.gradle.kts, proguard-rules.pro
    ├── google-services.json               <-- YOU ADD THIS (§2.6)
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (values, values-night, xml/file_paths.xml)
        └── java/com/example/financetracker/
            ├── FinanceApp.kt              offline persistence + notification channel
            ├── MainActivity.kt
            ├── data/model/Models.kt
            ├── data/repository/ AuthRepository.kt, FinanceRepository.kt
            ├── util/ Validators, ErrorMapper, Money, DateFilter, NotificationHelper, CsvExporter
            └── ui/
                ├── AppNav.kt, theme/Theme.kt, components/Widgets.kt
                ├── auth/ AuthViewModel, AuthScreens (login + sign-up), ForgotPassword{ViewModel,Screen}
                ├── main/ MainViewModel (shared), MainScaffold (pinned top-bar totals)
                ├── dashboard/ DashboardScreen, DonutChart
                └── capture/ CaptureScreen
```

Firestore data model: `users/{uid}/transactions/{id}` (amount, type, category, date, note),
`users/{uid}/categories/{id}` (name), `users/{uid}/budgets/{id}` (category, limit). Server-only: `passwordOtps/{uid}`, `mail/{id}`.

## 2. Firebase console setup

1. Go to <https://console.firebase.google.com> → **Add project** → name it → continue (Analytics optional).
2. **Add Android app:** Project settings (gear) → **Your apps** → Android icon.
   - Package name: `com.example.financetracker` (must match `applicationId` and `namespace`; if you rename the package, change it in Gradle, the source tree and here).
   - Add your debug **SHA-1** (see §2.7). Click **Register app**.
3. **Authentication** → Get started → **Sign-in method** → enable **Email/Password** (leave "Email link" off).
4. **Firestore Database** → Create database → choose a location close to your users (cannot be changed later) → start in **production mode**.
5. **Firestore rules:** Firestore → Rules tab → paste the contents of `firestore.rules` → Publish (or `firebase deploy --only firestore:rules`).
6. **google-services.json:** download it from the Android app card and place it at **`app/google-services.json`** (same folder as `app/build.gradle.kts`, NOT inside `src`).
7. **SHA-1 (debug):** in a terminal run
   - macOS/Linux: `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`
   - Windows: `keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android`
   - or Android Studio → Gradle panel → `app > Tasks > android > signingReport`.
   Paste it into Project settings → your Android app → **Add fingerprint**. Re-download `google-services.json` afterwards. (Email/password works without SHA-1, but add it now so Google sign-in later doesn't bite you; release builds need the release/Play-signing SHA-1 too.)

## 3. Run in Android Studio

Requirements: Android Studio (current stable), JDK 17 (bundled), Android SDK 35.

1. **File > Open** → select the `FinanceTracker` folder (not `app`). If you'd rather start from the template: **File > New > New Project > Empty Activity**, package `com.example.financetracker`, min SDK 24, then copy every file from this project over the generated ones.
2. Wait for **Gradle sync**. Accept any prompt to update the Gradle wrapper. If `gradlew` is missing, run `gradle wrapper --gradle-version 8.9` once, or let Studio manage Gradle.
3. Confirm `app/google-services.json` exists (§2.6).
4. **Emulator:** Tools > Device Manager > Create device (choose an image with **Google Play / Google APIs**, API 30+ recommended) → Run ▶ the `app` configuration.
5. **Physical device:** Settings > About phone > tap *Build number* 7× → Developer options → enable **USB debugging** → connect, accept the RSA prompt → pick the device in the toolbar → Run ▶. (Wireless: Device Manager > Pair devices using Wi-Fi.)
6. Android 13+: accept the notification permission prompt so budget alerts can appear.
7. Optional: add a launcher icon via **File > New > Image Asset**.

## 4. Deploy Cloud Functions (⚠ Blaze plan)

1. Upgrade: Firebase console → bottom-left **Upgrade** → Blaze → link billing account → set a budget alert.
2. Install tools: Node.js 22 LTS, then `npm install -g firebase-tools`, `firebase login`.
3. In the project root: `firebase use --add` (select your project) .
4. `cd functions && npm install && cd ..`
5. Install the email sender (§5), then `firebase deploy --only functions,firestore:rules`.
6. First deploy may ask you to enable APIs (Cloud Build, Artifact Registry, Cloud Scheduler) → answer **Y**.
7. Default region is `us-central1`. If you change it in `functions/index.js`, change `FirebaseFunctions.getInstance()` to `getInstance("your-region")` in `AuthRepository.kt` and `MainViewModel.kt`.

## 5. Email delivery (⚠ Blaze plan) – no secrets in code

The functions only write a document to the `mail` collection; the **Trigger Email from Firestore** extension sends it.

1. Firebase console → **Extensions** → *Trigger Email from Firestore* → Install.
2. Choose **mail** as the collection. For **SMTP connection URI** use e.g. `smtps://apikey@smtp.sendgrid.net:465` and set the **SMTP password** to your SendGrid API key. The extension stores the password in **Google Secret Manager**, never in your repo.
3. Set the default **From** address to a sender you verified with SendGrid (Single Sender or domain with SPF/DKIM). Gmail SMTP with an app password also works for testing.
4. Alternative without the extension: call SendGrid's API from the function using `defineSecret("SENDGRID_API_KEY")` (`firebase functions:secrets:set SENDGRID_API_KEY`) – replace `queueMail()` in `functions/index.js`.

**Never** commit API keys, put them in `strings.xml`, `BuildConfig`, or the app. Anything inside the APK is public. `google-services.json` is an identifier, not a secret; Firestore rules + Auth protect your data.

## 6. Monthly report scheduling

- `sendMonthlyReports` uses `onSchedule("0 8 1 * *", timeZone "Asia/Kolkata")` → deploying it **creates a Cloud Scheduler job automatically** (plus a Pub/Sub topic). View/pause/run it in Google Cloud Console → Cloud Scheduler.
- Test now without waiting: Cloud Scheduler → select job → **Force run**, or use the in-app menu **Send monthly report** (calls `sendMonthlyReportNow`, month-to-date).
- Free-tier implications: Scheduler has a small number of free jobs per billing account (this project uses one), Functions has a monthly free invocation/compute allowance, and the Trigger Email extension runs its own function per email. One report per user per month stays far inside typical free limits for a personal app. The loop sends sequentially (fine for hundreds of users; fan out with Cloud Tasks for thousands). Verify current prices at <https://cloud.google.com/scheduler/pricing> and <https://firebase.google.com/pricing>.
- Time zone: change `REPORT_TZ_OFFSET_MIN`, `REPORT_SCHEDULE_TZ`, `CURRENCY` at the top of `functions/index.js`.

## 7. Security notes

- **Rules:** a user can read/write only `users/{their uid}/…`; documents are schema-validated (positive amount, type enum, string lengths); everything else (incl. `passwordOtps`, `mail`) is denied to clients.
- **OTP design:** 6-digit code from `crypto.randomInt`, stored **salted + hashed**, 10-minute expiry, max 5 attempts (counted transactionally before comparison), 60-second resend cooldown, one-time use, constant-time compare, generic errors (no account enumeration), refresh tokens revoked after reset. Hardening ideas: HMAC with a Secret Manager pepper, Firebase **App Check** (enable and enforce for Functions/Firestore), per-IP throttling.
- **Email verification:** not enforced in this app. Add `sendEmailVerification()` after sign-up if you want only verified emails to receive reports.
- **Sign-out:** Firestore's local cache persists on the device; rules still protect server data. For shared devices call `FirebaseFirestore.terminate()` + `clearPersistence()` on sign-out.
- **CSV export** prefixes cells starting with `= + - @` to block spreadsheet formula injection.
- Release builds: R8 is on; model classes are kept via `proguard-rules.pro`.

## 8. Testing checklist

**Auth (Screen 1)**
- [ ] Invalid email ("abc") shows "Enter a valid email address"; 5-char password shows min-6 message
- [ ] Sign-up with new email works; mismatched confirm password is rejected; duplicate email shows "already exists"
- [ ] Wrong password shows "Incorrect email or password"; button shows spinner and is disabled while loading
- [ ] Airplane mode login shows "No internet connection"
- [ ] Session persists after killing/reopening the app; Sign out returns to login
- [ ] Back stack: after login, Back exits the app (does not return to login)

**Forgot password (Screen 1b)**
- [ ] Reset-link option: email arrives (check spam), link works, new password signs in *(Spark OK)*
- [ ] OTP: unknown email still shows the neutral message and no email is sent
- [ ] OTP: email arrives with 6 digits; correct code + new password succeeds; old password no longer works
- [ ] Wrong code 5× → "Invalid or expired code" and code is invalidated; resend within 60 s is silently ignored
- [ ] Code after 10 minutes is rejected; reusing a used code is rejected
- [ ] Function not deployed → friendly "not deployed (needs Blaze)" message, app doesn't crash

**Capture (Screen 3)**
- [ ] Amount empty / 0 / "abc" / "1.2.3" rejected; only digits and one dot can be typed
- [ ] Category required; "+ Add new category…" adds one, auto-selects it, and it persists after restart
- [ ] Duplicate/invalid category names are rejected in the dialog
- [ ] Date picker changes the saved date; note limited to 200 chars
- [ ] Save an expense and an income: top-bar balance changes immediately
- [ ] Offline (airplane mode): save works instantly, shows in lists, syncs after reconnect (check Firestore console)
- [ ] Document appears under `users/{uid}/transactions` with correct fields

**Dashboard (Screen 2)**
- [ ] Pinned Income / Expenses / Balance cards are visible on both tabs and update in real time; negative balance turns red
- [ ] This month / Last month / Custom range filter lists, chart and totals correctly (check boundary dates 1st and last day)
- [ ] Donut chart + legend match category sums; highest category is highlighted with "▲ highest"
- [ ] Set overall and per-category budgets; progress bars update; exceeding shows red warning card **and** one notification (grant permission on Android 13+)
- [ ] Raising a budget above spend clears the warning; notification isn't re-sent for the same limit/month
- [ ] Delete transaction asks for confirmation and updates totals
- [ ] Share CSV opens the share sheet; Save to Downloads writes a file (API 29+); opens cleanly in Excel/Sheets; notes with commas/quotes/newlines are intact

**Monthly report**
- [ ] Menu → Send monthly report → email arrives with income/expense/net/category table
- [ ] Cloud Scheduler *Force run* sends to all users
- [ ] Signed-out call is rejected (`unauthenticated`)

**Security / platform**
- [ ] Firebase Rules Playground: user A cannot read `users/B/transactions`; unauthenticated denied; `amount: -5` denied
- [ ] Dark mode (device setting) renders correctly on all screens, including dialogs
- [ ] Rotate device mid-form: entered values are kept
- [ ] Release build (`assembleRelease`) still deserialises Firestore data (R8 rules)

## 9. Troubleshooting

| Symptom | Fix |
|---|---|
| **Gradle sync: "Plugin … not found" / version mismatch** | Check root `build.gradle.kts` versions: AGP 8.7.x needs Gradle ≥ 8.9 and JDK 17 (File > Settings > Build Tools > Gradle > Gradle JDK = 17). Use *File > Project Structure > Suggestions* or the AGP Upgrade Assistant for newer versions. |
| **"Could not resolve …" / offline** | Check proxy/VPN, then *File > Sync Project*. Ensure `google()` and `mavenCentral()` are in `settings.gradle.kts`. |
| **"File google-services.json is missing"** | Put it in `app/` (not `app/src`, not project root). |
| **"No matching client found for package name"** | Package in `google-services.json` ≠ `applicationId`. Re-register the app or fix the id, re-download the file. |
| **google-services plugin mismatch / "Please fix the version conflict"** | Keep `com.google.gms.google-services` in the root plugins block with `apply false`, applied in `app/build.gradle.kts`. Use one Firebase BoM and no version numbers on Firebase libs. |
| **Kotlin / Compose compiler error ("requires Kotlin 1.9.x")** | This project uses Kotlin 2.0.x with `org.jetbrains.kotlin.plugin.compose`. Remove any `composeOptions { kotlinCompilerExtensionVersion }` if you merge old code. |
| **Dex / "java.time" crash on API 24–25** | Core library desugaring must stay enabled (already set) and the `desugar_jdk_libs` dependency present. |
| **Auth error 10 / DEVELOPER_ERROR, or "API key not valid"** | Add the **SHA-1** (§2.7) for the keystore you're running with (debug vs release vs Play App Signing), re-download `google-services.json`, clean & rebuild. |
| **`INVALID_LOGIN_CREDENTIALS` / "Incorrect email or password"** | Newer Auth projects return one generic error for wrong email *and* wrong password (email-enumeration protection). That's expected. |
| **Email/Password sign-in "operation not allowed"** | Enable Email/Password in Authentication → Sign-in method. |
| **Firestore `PERMISSION_DENIED`** | Not signed in; rules not published; writing a field not in the allow-list (`validTx`); amount ≤ 0; category > 30 chars. Debug with Rules Playground and Logcat tag `Firestore`. |
| **"The query requires an index"** | Dashboard queries here are single-field and need none. If you add multi-field queries, open the link in the error to create the index. |
| **Data never syncs** | Check emulator internet; Firestore database not created; wrong database location/ID. Writes made offline sync later (they are not awaited by design). |
| **Functions: `NOT_FOUND` / `UNAUTHENTICATED` / `INTERNAL`** | Not deployed or wrong region (§4.7); project not on Blaze (deploy fails with a billing error); see `firebase functions:log`. |
| **Deploy: "Your project must be on the Blaze plan"** | Upgrade (§4.1) or use the free reset-link flow. |
| **Emails not arriving** | Check the `mail` doc's `delivery.error`; verify the sender in SendGrid; check spam; confirm the extension's collection is `mail`. |
| **No notification appears** | Android 13+ permission denied (Settings > Apps > Finance Tracker > Notifications); the alert fires once per budget/month/limit – change the limit to retest. |
| **Emulator can't open the CSV/Share** | Use an image with Google APIs; Downloads save needs API 29+, older versions fall back to the share sheet. |
| **"Unsupported class file major version"** | Gradle JDK isn't 17. |

## 10. Design notes & optional extras

- The chart is a dependency-free `Canvas` donut (no Vico/MPAndroidChart version risk). To switch, add Vico (`com.patrykandpatrick.vico:compose-m3`) and replace `DonutChart`.
- PDF export is not included; add one with `android.graphics.pdf.PdfDocument` using the same `rangeTransactions` list.
- Pinned cards show **all-time** totals; the dashboard card below shows totals for the selected date range.
- Budgets are evaluated against the **current calendar month**, independent of the range filter.
- Writes are fire-and-forget so the UI never blocks offline; failures (e.g. permission denied) surface as a snackbar.
- Hosting: `firebase deploy --only hosting` publishes `public/index.html` (free on Spark).
