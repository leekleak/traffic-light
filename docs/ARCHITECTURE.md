# Architecture Overview

## Module structure

The Gradle project contains the following modules:

| Module | Responsibility |
|---|---|
| `:app` | Main application: screens, view models, domain managers, Room database, services, widgets, and notifications. |
| `:core` | Shared Compose UI components, theme, navigation primitives, chart helpers, and formatting utilities (`com.leekleak.core.*`). |
| `:shizukuIntegration` | Shizuku multi-SIM integration used by the `full` flavor. |
| `:iperfIntegration` | iPerf3 network speed-test integration used by `full` and `play`. |
| `:baselineprofile` | Baseline profile generation module. |

## Layering

The app follows a pragmatic layered structure with Koin dependency injection:

- **UI (`ui/`)**: Compose screens, reusable UI components, previews, and view models.
  - `ui/app` hosts the root `App` composable and navigation back stack.
  - `ui/navigation` contains `NavKeys`, `NavigationManager`, `NavigationModule`, and deep links.
  - Feature packages: `overview`, `plans`, `history`, `datausage`, `tools`, `settings`,
    `permissions`.
- **View models (`*.VM.kt`)**: Hold screen state, apply `androidx.appstate.transform` for reactive
  state derivation, trigger refresh on lifecycle resume, and delegate to logic/managers.
- **Logic / domain (`ui/*Logic.kt`, `model/`)**: Business calculations and Android API access.
  - `NetworkUsageManager` wraps `NetworkStatsManager`.
  - `DataPlanManager`, `DataPlanLogic`, `PlanBudget`, `AppManager`, `PermissionManager`.
  - `DataUsageLogic` aggregates daily mobile/Wi-Fi usage and monthly totals.
- **Data (`database/`)**: Room database (`AppDatabase`) storing data plans, plus DataStore-backed
  preference repositories (`AppPreferenceRepo`, `HistoryPreferenceRepo`).
- **Services (`services/`)**: Foreground notification service, notification builders, overlay
  window, boot receiver.
- **Widgets (`widget/`)**: Glance app widgets and configuration activity.
- **Integrations**: Flavor-specific providers for Shizuku and Play services.

## Navigation

Navigation uses AndroidX Navigation 3 (`NavDisplay` + `NavKey` back stack) managed by a custom
`Navigator` in `:core`.

- Main destinations are `mainScreens`: `OverviewKey`, `DataPlansKey`, `HistoryKey`,
  `DataUsageKey`, and `ToolsKey`.
- `NavigationManager` shows a floating bottom navigation bar on compact windows and a vertical
  navigation rail on medium/wide windows.
- `NavigationModule` registers Koin navigation entry providers that obtain view models and pass
  state/callbacks to screens.
- Navigation state is represented by `@Serializable` `NavKey` objects in `NavKeys.kt`.

## Dependencies at a glance

- AndroidX Compose Material 3 / Material 3 Expressive, Navigation 3, Lifecycle, DataStore.
- Koin 4 with Koin annotations and Koin Compose Navigation 3.
- Room 3 (database schema exported under `app/schemas/`).
- Haze for blur effects, Coil for images, Timber for logging, kotlinx.serialization.
- Glance app widgets and WorkManager runtime.
- Tests: JUnit 4, MockK, Robolectric, kotlinx-coroutines-test.
