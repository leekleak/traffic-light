# Project Requirements

## Functional requirements

### Network monitoring
- Measure current download and upload speed and cumulative traffic.
- Track traffic for cellular and Wi-Fi networks separately.
- Use Android's `NetworkStatsManager` for historical and per-app usage.
- Reconcile per-UID bucket totals with the device total to include other users / Secure Folder usage.
- Require Usage Access (`PACKAGE_USAGE_STATS`) permission to read Android network statistics.
- Support boot re-start of monitoring/notifications through `RECEIVE_BOOT_COMPLETED`.

### Data plans
- Configure one or more data plans tied to SIM subscribers.
- Track plan usage against budgets, reset periods, extras, expiry, and rollover.
- Show plan notifications and budget/safety warnings.
- Support multiple SIMs on the full flavor when Shizuku is available.

### History and overview
- Show usage for today, this week, and a selected calendar month.
- Show hourly, daily, weekly, and monthly history graphs.
- Filter history by data type, direction, foreground/background state, and app.
- Display top-app usage and app-level breakdowns.
- Retain at most 90 days, 16 weeks, or 4 months of selectable history in the UI query window
  (limited by what Android's network statistics store retains).

### Data Usage
- Provide a **Data Usage** navigation destination in the main navigation.
- Display a table with columns **Date**, **Mobile**, **WiFi**, and **Total**.
- Always display exactly 30 daily rows: Today followed by the previous 29 calendar days in
  descending order; label the current day as "Today"; include days with no recorded traffic.
- Show `0 MB` for zero usage in Mobile or WiFi.
- Calculate Total as Mobile + WiFi.
- Display **Last 7 Days** (today + previous 6 calendar days) and **Last 30 Days** (today +
  previous 29 calendar days) summary rows after the daily rows, visually distinct from ordinary
  rows.
- Display a sticky **This Month** summary footer with current calendar-month (first day of month
  through today) Mobile, WiFi, and Total values, fixed at the bottom.
- Calculate each summary period independently from real data; respect local timezone and calendar
  day boundaries; avoid double-counting; do not present unavailable data as confirmed zero usage.
- Load real data from the existing `NetworkUsageManager`; never fabricate historical data.
- Recalculate when the calendar day changes or usage records change.
- Provide loading, populated, empty, error, and permission-required states.
- Keep summary values synchronized with any horizontal table scrolling.

### Widgets, notifications, and overlays
- Provide home-screen widgets, persistent speed/plan notifications, and an optional floating
  network speed overlay.

## Non-functional requirements

- Keep all user network usage on-device; the app has no account or cloud backend.
- Preserve battery efficiency compared with continuous polling alternatives.
- Keep UI work on the main thread and network-statistics queries off the main thread.
- Respect Android safe areas, bottom navigation/rail insets, and compact/large screen sizes.
- Preserve existing app behavior and visual identity when extending features.
- Avoid duplicate network monitoring mechanisms and unnecessary dependencies.
- Support light/dark themes and Material You colors.
- Keep business logic testable outside Compose/Android UI where practical.
