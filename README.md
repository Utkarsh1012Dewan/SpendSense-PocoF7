# SpendSense — On-Device Expense Tracker for POCO F7

**SpendSense** is a privacy-first, ultra-lightweight native Android app (Kotlin + Jetpack Compose + Material 3 + Room) built specifically for your **POCO F7** (`arm64-v8a` • **Xiaomi HyperOS 3.0.304.0.WOLINXM.C06** • **Android 16 / API 36**).

## Target Device Spec
- **Device**: POCO F7 (`arm64-v8a` native filter only — no unused x86 / 32-bit libs)
- **OS**: Xiaomi HyperOS `3.0.304.0.WOLINXM.C06`
- **Android**: `16` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **Version**: `1.1.0` (`versionCode = 2`)

## Privacy, Battery & RAM Guarantees
- **NO `INTERNET` permission** — messages and spending history never leave your phone.
- **Google Messages Only** — `GoogleMessagesListenerService` immediately drops every notification whose package name is not `com.google.android.apps.messaging`.
- **Zero-Polling Background Design**:
  - No `FOREGROUND_SERVICE`, no `WAKE_LOCK`, no `RECEIVE_BOOT_COMPLETED`, no `SCHEDULE_EXACT_ALARM`, no `WorkManager`, no periodic timers, no analytics SDKs.
  - Event-driven only: Android wakes the listener solely when a Google Messages notification arrives.
  - Fast zero-regex financial pre-filter rejects 98%+ of personal texts in microseconds *before* launching coroutines, querying SQLite, or writing SharedPreferences.
  - Bounded 64-entry RAM LRU cache (~8 KB) skips repeated RCS delivery/edit notification updates without disk I/O.
  - Single-query `HashSet` deduplication and batched SQLite inserts during optional SMS history backfill.
  - Hoisted compiled Regex singletons + 1,000-char input cap prevent ReDoS or OOM on huge spam/MMS payloads.
  - `CoroutineExceptionHandler` + safe Android 16 `Bundle` parcelable handling + `"Sensitive notification content hidden"` skip prevent crashes.

## Key Features
1. **Google Messages Live Capture** — tracks SMS & RCS transaction alerts (HDFC, ICICI, SBI, Axis, Kotak, IDFC First, OneCard, PhonePe, GPay, Paytm, ATM, NEFT, refunds).
2. **Optional Past SMS Backfill** — one-tap local scan (`30 Days`, `90 Days`, or `All Time`) in **Setup** with UTR/UPI Ref deduplication.
3. **Smart Categories & Dedicated Sections** — Food & Dining, Groceries, Health & Medical, **Video Gaming** (Steam, PlayStation, Xbox, Epic, Riot/Valorant, Nintendo, Discord Nitro, etc.), Shopping, Transport & Fuel, Bills & Utilities, Entertainment, Cash & ATM, Education & Work, Transfers & Self, Income & Refunds, and Unknown. Create unlimited custom categories with colors, icons, and monthly budgets.
4. **Unknown Inbox & Rule Learning** — unrecognized payments land in the **Unknown** tab (with badge count). Categorize once, give it a friendly display name, leave **Remember for next time** enabled (matching by exact UPI/payment address, merchant contains, or message keyword), and optionally bulk-apply to matching existing Unknown entries with Undo support. User-learned rules always override built-in keywords.
5. **Quick `+ Add Cash` Button** — always-accessible button to log cash expenses, cash received, or manual digital entries with category chips and quick `+₹50 / +₹100 / +₹500 / +₹1000` buttons.
6. **Message Parser Tester & Local CSV Export** — test any SMS live against built-in keywords and your learned rules, load/clear demo data, and export your ledger as CSV locally.

## Installing on Your POCO F7 (HyperOS 3 / Android 16)
1. Download `SpendSense.apk` from the latest build/project attachment and tap to install.
2. Open **SpendSense → Setup** and follow the 3-step checklist:
   1. **Open App Info → ⋮ (top-right) → Allow restricted settings** (required for sideloaded APKs on Android 13–16).
   2. **Enable Notification Access** → jumps straight to SpendSense's toggle → turn on **SpendSense (Google Messages Only)**.
   3. **Battery Settings** → set to **No restrictions** (zero background loops run) & enable **Autostart** in App Info so HyperOS 3 keeps the listener bound.
3. *(Optional)* Tap **Try Demo Data** on Home or **Backfill Past Bank SMS** in Setup.

## Building From Source
Requires JDK 17+, Gradle 8.8+, and Android SDK 36 (`android-36`):
```bash
gradle clean testDebugUnitTest lintDebug assembleRelease
```
Minified `arm64-v8a` APK output: `app/build/outputs/apk/release/app-release.apk`
