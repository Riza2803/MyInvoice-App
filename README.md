# MyInvoice

![MyInvoice Banner](assets/banner.png)

Native Android app built with Kotlin and Jetpack Compose to record orders, manage a product catalog, sign invoices on-device, and export or print invoices offline-first. Invoice data is stored locally using Room, while invoice payloads and signature images are encrypted with keys managed by Android Keystore (AES/GCM).

## Key Features

- **Flexible Business Profile:** New users enter their business name on first launch and can update it anytime from the home screen.
- **Invoice & Date Management:** Create drafts or final invoices, track order and delivery dates (`DD/MM/YYYY`), enter fractional quantities (such as `1.5 kg`), apply discounts, view edit history, and delete individual or grouped invoices.
- **Product Catalog:** Save product names, units, and unit prices for quick autofill when creating invoices.
- **Two-Party Digital Signatures:** Both seller and receiver can sign directly on screen, or reuse a saved seller signature template. Signing requires device screen-lock verification and locks invoice amounts after the first signature.
- **PDF & PNG Export / Print:** Preview documents in-app, then save, share, or print in A4, 58 mm, and 80 mm layouts through the Android print dialog or PDF/PNG export.
- **Scheduled Reminders:** Set per-invoice reminders or enable daily scheduled reminders (WIB) for unsent invoices using `AlarmManager` and `WorkManager`.
- **Security & Privacy:** AES/GCM encryption via Android Keystore, optional app lock on launch (`AppLock`), and local-only storage with no external server.

## Running the App

Open this project folder in Android Studio with JDK 17, Android SDK Platform 37, and Build Tools 36.0.0. Minimum supported version is Android 8.0 (API 26).

```sh
./gradlew assembleDebug
./gradlew installDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Checks

```sh
./gradlew testDebugUnitTest lintDebug
```

Project specifications are available in [PRD](docs/prd.md), [scenarios](docs/scenario.md), and [diagrams](diagrams/).
