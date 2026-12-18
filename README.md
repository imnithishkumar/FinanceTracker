# Finance Tracker

A personal finance monitoring Android app built with **Kotlin**, **Jetpack Compose (Material 3)** and **Firebase**. Track income and expenses, see where your money goes, set budgets with alerts, and get a monthly summary by email.

<!-- Add screenshots here, e.g.
<p float="left">
  <img src="docs/dashboard.png" width="220" />
  <img src="docs/add.png" width="220" />
  <img src="docs/budget.png" width="220" />
</p>
-->

## Features

- **Authentication:** email/password sign-up and login with validation and clear error messages
- **Password reset:** 6-digit OTP sent by email (10-minute expiry), with Firebase's reset link as a free fallback
- **Dashboard:** Income, Expenses and Balance cards pinned in the top bar on every screen
- **Spending breakdown:** donut chart by category, with the highest-spending category highlighted
- **Budgets:** overall or per-category monthly limits, a visual warning, and a local notification when exceeded
- **Date filters:** this month, last month, or a custom range
- **Add transactions:** amount, type, category (create new ones on the fly), date and note
- **Export:** CSV via the share sheet or saved to Downloads
- **Monthly report:** scheduled email summary, plus a manual "Send monthly report" button
- **Offline support:** Firestore persistence, with changes syncing when you reconnect
- **Dark mode:** follows the system theme

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM + Repository pattern, StateFlow |
| Backend | Firebase Authentication, Cloud Firestore |
| Serverless | Firebase Cloud Functions (Node.js): OTP reset, scheduled reports |
| Email | Firebase "Trigger Email from Firestore" extension (SMTP / SendGrid) |
| Hosting | Firebase Hosting (optional landing page) |
| SDK | Min 24, Target 35 |

## Project structure

```
FinanceTracker/
├── app/                      Android app
│   └── src/main/java/com/nerdants/financetracker/
│       ├── data/             models + repositories (Auth, Finance)
│       ├── ui/               auth, dashboard, capture, main, theme, components
│       └── util/             validators, CSV export, notifications, date filter
├── functions/                Cloud Functions (OTP reset, monthly reports)
├── public/                   optional Hosting landing page
├── firestore.rules           per-user security rules
└── firebase.json
```

Firestore data lives under `users/{uid}/transactions`, `users/{uid}/categories` and `users/{uid}/budgets`.

## Getting started

### Prerequisites
- Android Studio (current stable), JDK 17, Android SDK 35
- A Firebase project
- Node.js 22 and the Firebase CLI (only for Cloud Functions)

### 1. Clone
```bash
git clone https://github.com/<your-username>/FinanceTracker.git
```

### 2. Connect Firebase
1. In the [Firebase console](https://console.firebase.google.com), create a project and add an **Android app** with package name `com.nerdants.financetracker`.
2. Enable **Authentication > Email/Password**.
3. Create a **Cloud Firestore** database and publish the rules from `firestore.rules`.
4. Download `google-services.json` and place it in the `app/` folder.
   This file is project-specific and is not committed to this repo.
5. Add your debug SHA-1 under Project settings > your Android app.

### 3. Run
Open the project in Android Studio, let Gradle sync, then run on an emulator or a USB-debugging device.

### 4. Cloud Functions (optional, needs the Blaze plan)
```bash
cd functions && npm install && cd ..
firebase use --add
firebase deploy --only functions,firestore:rules
```
Then install the **Trigger Email from Firestore** extension with `mail` as the collection and your SMTP/SendGrid settings. Credentials are stored by the extension in Secret Manager, never in code.

## Firebase plans

| Feature | Spark (free) | Blaze (pay-as-you-go) |
|---|---|---|
| Auth, Firestore, dashboard, budgets, CSV export | Yes | Yes |
| Password reset by emailed link | Yes | Yes |
| OTP reset, monthly report emails | No | Yes |

Blaze has a monthly free tier for Cloud Functions, but it needs a billing account. Check current pricing at <https://firebase.google.com/pricing>.

## Security

- Firestore rules restrict each user to their own documents and validate transaction fields
- OTPs are salted and hashed, expire in 10 minutes, allow 5 attempts, and are single-use
- Password reset responses don't reveal whether an account exists
- CSV exports neutralise spreadsheet formula injection
- No API keys or secrets are stored in the app or the repo

## Roadmap

- [ ] PDF export
- [ ] Recurring transactions
- [ ] Email verification on sign-up
- [ ] Charts over time (monthly trends)
- [ ] Unit and UI tests

## License

Add a license of your choice (for example MIT) in a `LICENSE` file.

## Author

**Nithish Kumar S**
