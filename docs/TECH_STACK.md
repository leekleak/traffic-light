# Technology Stack

Versions are defined centrally in `gradle/libs.versions.toml`.

## Build

- Android Gradle Plugin `9.5.3`
- Gradle wrapper (see `gradle/wrapper/gradle-wrapper.properties`)
- Kotlin `2.5.0`
- Kotlin Compose compiler plugin
- KSP `2.3.7`
- AndroidX Room 3 Gradle plugin `3.0.3`
- AboutLibraries `15.3.0`
- Koin compiler plugin `1.2.4`
- Android SDK: compile/target 37, min 28
- Java 21 toolchain available in the environment

## Application libraries

- Jetpack Compose UI `1.13.1`, Material 3 `1.5.0`
- Activity Compose `1.13.1`, Core KTX `1.20.0`
- Navigation 3 runtime/UI `1.2.2`
- Lifecycle `2.11.1` (view model navigation 3, service)
- Koin BOM `4.2.2` (`koin-core`, `koin-compose-viewmodel`, `koin-compose-navigation3`, annotations)
- AppState Transform `1.0.0-alpha05`
- DataStore `1.3.0`
- Room 3 runtime/compiler `3.0.3`
- Glance AppWidget `1.3.0-alpha02`, WorkManager `2.12.0`
- Haze `2.3.0`, Coil Compose `3.7.0`
- Timber `5.0.1`
- kotlinx.serialization JSON `1.13.0`
- AboutLibraries `15.3.0`
- Play Review `2.0.2` (play flavor only)
- Shizuku `13.1.5` (full flavor integration)
- Baseline Profile / Profile Installer

## Testing

- JUnit `4.13.2`
- MockK `1.14.13`
- Robolectric `4.18.1`
- kotlinx-coroutines-test `1.11.0`
- AndroidX Test Core `1.7.0`
- UiAutomator `2.4.1` (baseline profile tests)

The Data Usage feature adds no new libraries or permissions.
