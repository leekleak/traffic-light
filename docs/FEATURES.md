# Application Features

## Overview
- Shows the selected data type (Cellular/Wi-Fi) total and a graph for Today, This Week, or This
  Month.
- Uses `OverviewLogic` / `OverviewVM`; refreshes on resume and persists data type/range preferences.
- Shows top apps and active data-plan cards; tapping a plan opens the Plans tab for that plan.

## Data Plans
- Lists configured data plans, supports selection, Shizuku grant/hint, and plan configuration.
- `DataPlanManager`, `DataPlanLogic`, `PlanBudget`, and `DataPlanConfigVM` implement budgets,
  resets, extras, rollover, expiry, warnings, notifications, and widget data.
- Plans are stored in Room (`AppDatabase`) with migrations 1→5.

## History
- Displays a selectable bar graph and list of app usage across Hour, Day, Week, and Month
  timespans.
- Filters by primary/secondary query: data type, direction, foreground/background state, and app.
- Opens an app detail bottom sheet with a breakdown by type/direction/state.
- Supports Shizuku stopped indicator on builds where Shizuku is enabled.

## Data Usage
- Main-navigation tab showing a 33-row usage table with four columns:
  - **Date** (Today / formatted historical dates), **Mobile**, **WiFi**, **Total**.
  - Exactly 30 daily rows: Today plus the previous 29 calendar days, newest first; zero values
    displayed as `0 MB`; days with no traffic are included.
  - **Last 7 Days** summary row (today + previous 6 calendar days).
  - **Last 30 Days** summary row (today + previous 29 calendar days).
  - Fixed **This Month** footer with calendar-month Mobile, WiFi, and Total.
  - Period summary rows are visually distinct from ordinary daily rows; This Month stays pinned
    at the bottom.
- Data originates from the existing `NetworkUsageManager` (30-day daily query plus independent
  exact-range period queries); no historical values are fabricated.
- Includes loading, empty, error, and permission-required states.
- Recalculates on resume, retry, permission changes, and local calendar-day changes.
- Horizontally scrolls as one synchronized table when the viewport is narrower than 360 dp;
  the footer shares the table's scroll state.

## Tools
- Notification settings and previews, overlay settings, iPerf3 (full/play), and related advanced
  configuration screens.

## Settings
- Theme selection (Auto/Light/Dark, Material You variants), blur effects, speed metric, size
  metric (base 1000/1024), speed bits, and licenses.

## Notifications and service
- Foreground service (`NotificationService`) keeps a persistent status-bar notification with
  speed/plan usage; supports Classic, Split, and Live notification styles, AOD mode, thresholds,
  and channels.

## Overlay
- Optional floating speed overlay (`OverlayWindow`) with graph/text/split content, size, spacing,
  slim mode, and portrait-only options; requires overlay permission.

## Widgets
- Glance widgets for data plans with configuration activity and periodic refresh worker.

## Permissions
- `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`,
  `POST_NOTIFICATIONS`, `POST_PROMOTED_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`,
  `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `INTERNET`
  (removed in lite), `PACKAGE_USAGE_STATS`.
