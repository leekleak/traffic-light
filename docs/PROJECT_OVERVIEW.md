# Project Overview

Traffic Light is an open-source Android network monitor and data-plan tracker. Its main purpose is to
show live network speed and historical internet usage while keeping usage data on the device.

The application is a native Android app written in Kotlin with Jetpack Compose. It ships in three
product flavors:

- **full**: all features, including multi-SIM tracking through Shizuku and iPerf3.
- **play**: Google Play build with iPerf3 and Play review support, without Shizuku.
- **lite**: minimal build without Shizuku, iPerf3, or the `INTERNET` permission.

## Core capabilities

The app reads network statistics from Android's `NetworkStatsManager` (using Usage Access
permission) and presents them through:

- An **Overview** screen with usage totals, historical graphs, top apps, and data-plan cards.
- **Data Plans** with multiple SIMs, budgets, extras, rollover, notifications, and widgets.
- **History** with selectable date ranges, app-level usage, filters, and graphs.
- **Data Usage** with a daily Mobile / WiFi / Total table and a current-month summary footer.
- **Tools** for notification, overlay, network test, and integration settings.
- Persistent notifications, status-bar network indicators, home-screen widgets, and an optional
  floating speed overlay.

## Platform support

- Minimum Android SDK: 28 (Android 9)
- Target / compile SDK: 37
- Supported ABI filters for native libraries: `armeabi-v7a`, `arm64-v8a`, `x86_64`
- UI supports light and dark themes, Material You dynamic color, and adaptive navigation
  (floating bottom bar on compact windows, navigation rail on wider windows).
