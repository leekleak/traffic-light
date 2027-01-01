# Feature Roadmap

## Existing (implemented in this repository)

- Live speed tracking with persistent notifications (Classic, Split, Live; AOD mode; silent
  thresholds).
- Status-bar network indicator and optional floating speed overlay.
- Overview screen with Today/Week/Month graphs, top apps, and data-plan cards.
- History screen with Hour/Day/Week/Month graphs, filtering by type/direction/state/app, and
  app detail breakdowns.
- Data plans with budgets, extras, rollover, reset periods, warnings, notifications, and widgets.
- Multi-SIM tracking through Shizuku on the full flavor.
- iPerf3 speed test integration on full/play flavors.
- **Data Usage** tab with 30 daily Mobile/WiFi/Total rows, Last 7 Days and Last 30 Days summary
  rows, and fixed current-month summary footer.
- Settings for themes, blur, metrics, and licenses.

## Planned / possible improvements (not implemented)

- Additional historical grouping or export options for Data Usage (e.g., CSV/share).
- User-selectable history range in Data Usage.
- Persisted app-side daily snapshots if longer retention than Android's network statistics store is
  needed (would require a new Room table/migration and careful deduplication).
- Further adaptive layout refinements for large-screen Data Usage presentation.
