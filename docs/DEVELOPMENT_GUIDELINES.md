# Development Guidelines

## Getting started

1. Use JDK 21 (the environment provides Temurin 21) and an Android SDK with platform 37 /
   build-tools 37 installed. `ANDROID_HOME` must point at the SDK.
2. Gradle wrapper is used: `./gradlew`.
3. Build/test commands:
   - Unit tests: `./gradlew :app:testFullDebugUnitTest`
   - All flavors unit tests (as applicable): `./gradlew test`
   - Debug APK (lite, no native iPerf): `./gradlew :app:assembleLiteDebug`
   - Debug APK (full/play): `./gradlew :app:assembleFullDebug` — requires the
     `iperfIntegration/src/main/cpp/iperf` submodule (esnet/iperf) to be checked out.
   - Static checks: `./gradlew :app:lintFullDebug`
4. `local.properties` is intentionally ignored by git; use `ANDROID_HOME` or create it locally.

## Coding conventions

- Kotlin official code style; keep formatting consistent with surrounding files.
- Follow existing package structure and feature folders (`ui/<feature>/<Screen>.kt`,
  `<Screen>VM.kt`, logic in `*Logic.kt` or `model/`).
- Screens are stateless composables receiving `uiState` and callbacks; view models expose
  `State<UiState>` via `androidx.appstate.transform`.
- Use Koin DI: register managers/repositories in appropriate modules, view models in
  `viewModelModule`, navigation entries in `navigationModule`. Constructor injection is preferred;
  do not instantiate Android services directly in composables.
- Access `NetworkStatsManager` only through `NetworkUsageManager`; return `null` on denied access
  rather than zero.
- String resources live in `core/src/main/res/values/strings.xml` (shared `com.leekleak.core.R`).
  Icons are vector drawables in `core/src/main/res/drawable/`.
- Use Material theme roles instead of hardcoded colors; use `LocalSizeMetric` / `DataSize` for
  size formatting.
- Keep business logic (calculations, date grouping, formatting) in testable Kotlin classes/functions
  outside Compose.
- Avoid adding dependencies unless necessary; reuse existing libraries and components.
- Preserve existing architecture and unrelated code; do not rewrite unrelated screens.

## Testing conventions

- Unit tests use JUnit 4 + Robolectric where Android APIs/network stats are involved, with
  `FakeNetworkStats` for `NetworkUsageManager` and `TestClock` for deterministic dates.
- Use `kotlinx-coroutines-test` `runTest`.
- Set `UtcRule` for timezone-sensitive tests.
- Add tests for new business logic and calculations.

## Git and workspace rules

- Do not overwrite existing user changes; check `git status` before edits.
- Avoid destructive operations or deleting files without technical reason.
- Update documentation in `docs/` when changing architecture, data flow, permissions, or features.
