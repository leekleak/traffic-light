# Data Usage Feature

## Overview

The **Data Usage** main-navigation tab displays internet consumption in a four-column table
(Date, Mobile, WiFi, Total) with a pinned **This Month** summary footer. It follows the table
organization of Internet Speed Meter Lite while using Traffic Light's Material theme, typography,
cards/shapes, and navigation.

The table contains 33 rows in total:

1. 30 daily rows: **Today** followed by the previous 29 calendar days, newest first.
2. **Last 7 Days** summary row (rolling, today + previous 6 calendar days).
3. **Last 30 Days** summary row (rolling, today + previous 29 calendar days).
4. **This Month** summary row, fixed at the bottom of the screen (first day of the current calendar
   month through today).

## Architecture and component responsibilities

| Component | Responsibility |
|---|---|
| `ui/datausage/DataUsageLogic.kt` | Business logic: defines `DailyDataUsage`, `UsageTotals`, `DataUsageSummary`; queries 30 daily rows via `NetworkUsageManager.daysUsage` and queries the Last 7 Days, Last 30 Days, and This Month periods independently via `NetworkUsageManager.totalUsage`; reverses daily rows to newest-first and calculates local-midnight refresh delay. |
| `ui/datausage/DataUsageFormatter.kt` | Pure formatting helpers: `formatDataUsageSize` (uses existing `DataSize`, renders zero as `0 MB`) and `formatDataUsageDate` (`Today` or readable `MMM d, yyyy` date). |
| `ui/datausage/DataUsageVM.kt` | Koin view model; combines `NetworkUsageManager`, `PermissionManager`, refresh trigger and permission flow into `DataUsageUiState` (loading, permissionRequired, error, empty, populated); schedules a refresh when the local calendar day changes. |
| `ui/datausage/DataUsage.kt` | Stateless Compose screen and reusable private components: loading indicator, state message/placeholder, table header row, daily row, period summary rows (`DataUsagePeriodRow`), fixed monthly summary row (`DataUsageSummaryRow`), scroll-synced table wrapper, and preview. |
| `ui/navigation/NavKeys.kt` | Adds `DataUsageKey` and includes it in `mainScreens`. |
| `ui/navigation/NavigationManager.kt` | Adds the Data Usage tab to the bottom bar / navigation rail using existing `R.drawable.data_usage` icon and `R.string.data_usage`. |
| `ui/navigation/NavigationModule.kt` | Registers `navigation<DataUsageKey>` and wires `DataUsageVM` to `DataUsage`. |
| `ui/ViewModelModule.kt` | Registers `viewModel<DataUsageVM>()`. |

## Data collection

Data Usage reuses the existing network-monitoring stack and introduces no duplicate collector:

- `DataUsageLogic.loadSummary()` calls `NetworkUsageManager.daysUsage(startDate, endDate,
  UsageQuery(DataType.Mobile), UsageQuery(DataType.Wifi))` for exactly 30 local calendar days
  ending today.
- `NetworkUsageManager` reads Android `NetworkStatsManager` on `Dispatchers.IO` using existing
  transport indices (`TRANSPORT_CELLULAR` for Mobile and `TRANSPORT_WIFI` for WiFi), per-UID
  summary plus device-total reconciliation.
- Each day is a disjoint local-time range, so traffic is not double-counted. Mobile and WiFi are
  separate transports; Total = Mobile + WiFi.
- Last 7 Days, Last 30 Days, and This Month are each queried independently over their exact local
  calendar-day ranges with `NetworkUsageManager.totalUsage`, rather than derived from displayed
  rows. This avoids double counting and keeps This Month correct when it reaches before the 30
  displayed daily rows (for example, on the 31st of a month).
- No historical usage is fabricated; data comes from Android's stored statistics.
- `PermissionManager.usagePermission` drives the permission-required state; a `SecurityException`
  during any daily or summary query produces `null` → error state rather than misleading zeroes.
- Refresh occurs on lifecycle resume (matching other main screens), on retry, when permission
  state changes, and at the next local midnight while the screen stays open.

## Daily and period calculations

- **Daily rows**: always exactly 30 `DailyDataUsage(date, mobileBytes, wifiBytes)` entries for
  Today and the previous 29 calendar days, newest first. Total is computed on read as
  `mobileBytes + wifiBytes`. Days with no recorded usage remain in the table with `0 MB` values.
- **Last 7 Days**: independent sum over `[today - 6 days, today]` (7 calendar days including
  today).
- **Last 30 Days**: independent sum over `[today - 29 days, today]` (30 calendar days including
  today).
- **This Month**: independent sum over `[first day of current calendar month, today]`. This is
  the current calendar month, not a rolling 30-day window. The footer's Total is the sum of the
  monthly Mobile and WiFi values.
- All ranges use local-timezone calendar day boundaries, so month transitions, year transitions,
  and timezone offsets are handled by `LocalDate`/`ZoneId.systemDefault()`.

## UI details

- Header: Date (left), Mobile/WiFi/Total (right), `primary`/`onPrimary` colors.
- Cells use distinct Material roles: Date `primaryContainer`, Mobile `surfaceContainerLow`, WiFi
  `tertiaryContainer`, Total `secondaryContainer`; **Last 7 Days** and **Last 30 Days** use
  bolder `titleSmall` SemiBold cells with a stronger `secondaryContainer`/`surfaceContainerHigh`
  treatment; the fixed **This Month** footer uses `primary`/`tertiary`/`secondary` to stand apart.
- Rows are 44 dp tall with 4 dp gaps and 10 dp rounded cell corners for clear separation.
- The 30 daily rows and the two period summary rows scroll inside the `LazyColumn`. The
  **This Month** footer is outside the `LazyColumn` stack (so it stays visible) and the column
  includes the screen's bottom safe-area/navigation padding; the list sits above it so the last
  row is never hidden or overlapped.
- The table minimum width is 360 dp. On narrower viewports, header, rows, and footer share one
  `ScrollState` via `TableScrollRow`, keeping columns and summary horizontally synchronized.
- States:
  - Loading: no full-screen spinner; the table layout appears immediately with known dates and
    placeholder `—` values while the initial query runs. Refreshes keep the previous table visible
    until new data arrives, matching Overview/History behavior.
  - Populated: header + 30 daily rows + Last 7 Days + Last 30 Days + fixed This Month footer.
  - Empty: icon placeholder when loaded data has all zero usage.
  - Error: message + Retry action.
  - Permission required: explanation + Grant action that opens system Usage Access settings via
    `PermissionManager.askUsagePermission`.

## Permissions and storage changes

- No new Android permissions were added; the feature uses existing `PACKAGE_USAGE_STATS`
  (Usage Access) and existing `ACCESS_NETWORK_STATE`.
- No Room schema changes, migrations, or preference keys were added. Historical statistics remain
  provided by Android's NetworkStatsManager storage.

## Platform limitations

- Historical accuracy/retention depends on Android's network statistics store and OEM behavior;
  data older than what the OS retains cannot be shown and is not recreated by the app.
- Usage Access permission must be granted; otherwise the screen shows permission/error states.
- Multi-SIM separation follows existing app behavior (`subscriberId = null` unless integrated via
  Shizuku elsewhere); Android's OS stats are persisted across app restarts, while reboot/OEM
  behavior is OS-controlled.
- Displayed daily history is bounded to 30 calendar days (Today + previous 29 days); period
  summaries cover 7 days, 30 days, and the current calendar month.
- If Android cannot provide a requested range (for example revoked Usage Access), the screen shows
  the error state rather than presenting missing data as confirmed zero usage. Days inside the
  range with no recorded traffic are shown as `0 MB`.

## Building and testing

- Build debug lite flavor: `./gradlew :app:assembleLiteDebug`
- Build debug full flavor: `./gradlew :app:assembleFullDebug` (requires the esnet/iperf
  submodule under `iperfIntegration/src/main/cpp/iperf` to be checked out)
- Run full-debug unit tests: `./gradlew :app:testFullDebugUnitTest`
- Run lint: `./gradlew :app:lintFullDebug`
- Relevant new tests: `app/src/test/java/com/leekleak/trafficlight/ui/datausage/DataUsageLogicTest.kt`
  covering exactly 30 daily rows, Today first, descending dates, empty days, Last 7/30 day
  boundaries, independent This Month calculation, month/year transitions, local timezone
  boundaries, denial handling, empty-state detection, midnight refresh delay, zero formatting,
  metric formatting, and date labels.
