# VENTRO FASHIONS — Android application source

Native Android application built with Kotlin, Jetpack Compose, Room, WorkManager and Retrofit. Brand direction: black, champagne gold and cream.

## Current included functionality
- Native Home, Shop, Cart placeholder and Account screens.
- Customer registration and sign-in requests to the configured Cloudflare Worker.
- Encrypted local access-token storage. Public registration creates CUSTOMER accounts only.
- Online product catalogue retrieval and local Room caching for offline catalogue viewing.
- Periodic catalogue refresh when a network connection is available.
- Device-region country suggestion, manually selectable country and currency, with preferences retained.
- Separate server-supplied minor-unit price fields for USD, ZiG, ZAR, BWP, ZMW and GBP. Missing prices are shown as “Price not set”; no exchange rates are invented.
- Room migration from database version 1 to 2 for the additional currency price fields.

## Cloudflare configuration
Worker URL: https://ventro-fashions-api.ventrofashions.workers.dev
D1 database: `ventro-fashions`.

Backend source is in `cloudflare-backend/`. D1 migration `0003_multicurrency_prices.sql` must be applied to add the ZAR, BWP, ZMW and GBP price columns to an existing database. The Worker catalogue query expects those columns after migration. Each currency price must be entered by the store administrator; this source package does not include an admin product editor.

## Important incomplete work
This is not yet a complete retail release. The Cart screen is still informational; order creation, checkout, payment confirmation, order tracking, customer order history, admin/staff dashboards, inventory editing, reporting, email verification, password reset, edge rate limiting and a secure first-admin bootstrap workflow are not implemented end-to-end. No payment gateway is integrated.

## Build status
This package is Android Studio source, not an APK. It has not been compiled or device-tested in this environment. Open the project in Android Studio with Android SDK 35 installed, allow Gradle sync, then build the `app` debug APK. A successful build and real-device test are required before distribution.

## Build steps
1. Extract the ZIP.
2. Open the extracted project root in Android Studio.
3. Install Android SDK Platform 35 if prompted.
4. Sync Gradle.
5. Build > Build Bundle(s) / APK(s) > Build APK(s).
6. Test registration, login, online catalogue loading, offline catalogue viewing and currency selection on a physical Android device.

Never place secrets, signing keys, customer passwords or API tokens in source control.
