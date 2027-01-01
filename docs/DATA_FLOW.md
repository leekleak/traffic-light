# Data Flow

## Source of truth: Android NetworkStatsManager

`NetworkUsageManager` wraps `android.app.usage.NetworkStatsManager`. It maps app data types to
Android transport query indices:

- `DataType.Mobile` → `NetworkCapabilities.TRANSPORT_CELLULAR`
- `DataType.Wifi` → `NetworkCapabilities.TRANSPORT_WIFI`
- `DataType.All` → both transports

Queries are made with `querySummary` per UID and `querySummaryForDevice` for the device total.
For `DataState.All`, per-UID bucket totals are reconciled against the device total; any difference
(usage by other Android users / Secure Folder) is attributed to `otherUsersApp` so app lists do
not lose traffic and totals do not double-count.

`NetworkUsageManager` returns `null` when access is denied (`SecurityException`) instead of
returning zero, allowing screens to distinguish "unavailable" from "no usage".

## Traffic collection in the app

The app does not run its own packet counter for historical usage. It queries Android's persisted
network statistics on demand, using the Usage Access permission. Live speed notifications/overlays
use Android traffic/network callbacks and speed-tracking services (`services/`, `SpeedGraph`,
`NotificationService`).

## History and Data Usage flow

1. `HistoryVM` / `OverviewVM` / `DataUsageVM` request usage from managers on the UI dispatcher.
2. `NetworkUsageManager` performs `NetworkStatsManager` calls on `Dispatchers.IO` and returns
   domain data classes (`UsageData`, `TimespanUsage`, `BarValue`, etc.).
3. For Data Usage:
   - `DataUsageLogic.loadSummary()` determines today from an injectable `Clock` using the device's
     local timezone.
   - It requests `networkUsageManager.daysUsage(startDate, endDate, Mobile, Wifi)` for exactly 30
     calendar days ending today (inclusive), producing one `BarValue` per day where `y1` is
     mobile bytes and `y2` is Wi-Fi bytes.
   - The result is mapped to `DailyDataUsage(date, mobileBytes, wifiBytes)` and reversed so the
     newest day (Today) is first.
   - Last 7 Days (`today - 6 .. today`), Last 30 Days (`today - 29 .. today`), and This Month
     (`first day of current calendar month .. today`) are each queried independently over their
     exact local-day ranges via `NetworkUsageManager.totalUsage` for Mobile and Wi-Fi, so
     summaries are not derived from potentially incomplete/duplicated displayed rows.
   - Any daily or period query returning `null` (permission denial) makes the whole summary
     `null`, shown as an error state rather than fake zeroes.
4. `DataUsageVM` exposes `DataUsageUiState` through `transform`/`produceState`; permission state
   comes from `PermissionManager.usagePermission`. `refresh()` re-runs the load on screen resume,
   retry, permission change, or when the local calendar day changes while the screen is open.
5. `DataUsage` Compose screen renders permission / error / empty / table states. On initial load
   the table layout is shown immediately with `—` placeholders (no full-screen spinner), and
   refreshes retain the previous data until the new result arrives. All values are formatted in
   the UI using `LocalSizeMetric` and `DataSize`.

## Daily boundaries and accuracy

- Each calendar day is queried over `[day 00:00 local time, next day 00:00 local time)`.
- Adjacent day ranges are disjoint, preventing double-counting across day boundaries.
- Period summaries query their own exact ranges independently: Last 7 Days includes today and the
  previous 6 days; Last 30 Days includes today and the previous 29 days; This Month starts on the
  first day of the current calendar month.
- Mobile and Wi-Fi are queried separately by transport; Total is the byte sum.
- The app does not create artificial historical records. Historical availability depends on
  Android's network statistics storage retention and device behavior.

## Local storage

- **Room (`AppDatabase`)**: stores `DataPlan` entities only (schema version 5, migrations 1→5).
- **DataStore preferences (`AppPreferenceRepo`)**: settings, theme, metrics, notification/overlay
  options, overview preferences, Shizuku grant.
- **DataStore preferences (`HistoryPreferenceRepo`)**: persisted history filters/timespan.
- No new database tables or preference keys are added by Data Usage.

## Platform limitations

- Usage Access permission is required; without it `NetworkStatsManager` queries throw
  `SecurityException`, handled as unavailable/error.
- Historical per-day records are maintained by Android, not by this app. They survive app
  restarts because they live in system storage, but retention, rotation, and multi-user/reboot
  behavior are controlled by the OS/OEM and may be shorter on some devices.
- Some devices/OEMs restrict or return incomplete device-level statistics; the app cannot
  reconstruct traffic Android never recorded.
- Per-SIM separation requires Shizuku on supported builds; the default queries aggregate by
  transport with `subscriberId = null`, matching existing Overview/History behavior.
