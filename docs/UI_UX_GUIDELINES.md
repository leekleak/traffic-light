# UI/UX Guidelines

## Design system

- Theme: `MaterialExpressiveTheme` with custom light/dark schemes in `core/ui/theme/Color.kt`
  (seed `#6A9BFF`) or Material You dynamic colors depending on `Theme`.
- Accent roles: primary (blue) for mobile/primary actions, tertiary (amber) for Wi-Fi/secondary
  metrics, secondary (cyan) for supporting content. Error uses the Material error roles.
- Typography: Material 3 typography plus bundled Google Sans Flex via `googleSans()` helper and
  expressive fonts (`googleSansEmphasized`, etc.).
- Shapes: rounded Material shapes (`MaterialTheme.shapes.small/medium/large`) and expressive
  Material Shapes (e.g., `Cookie12Sided` placeholder icon containers).
- Surfaces: `surface`, `surfaceContainer*`, `surfaceContainerHighest`; avoid hardcoded colors so
  light/dark/dynamic themes work.
- Blur: Haze blur on top bars/floating nav bars when enabled; disabled fallback uses surface color.

## Navigation conventions

- Main tabs live in the floating bottom bar (compact) or vertical floating rail (wide) rendered
  by `NavigationManager`.
- Each main screen is a `NavKey` in `mainScreens`; selected state compares key class.
- Screens use `HazeScaffold` for the top title bar and safe-area padding. Main screens pass
  `extraPadding = LocalNavigationBarPadding.current` and `backAction = BackAction.None`.
- Detail screens use `BackAction.Normal`; sub-navigation uses `navigator.goTo(...)`, tab switching
  uses `navigator.setTo(...)`.
- Respect `LocalNavigationBarPadding` end inset for the side rail on wide screens.

## Screen patterns

- Use `LifecycleResumeEffect` to refresh data when returning to a screen/resumed.
- Use `useTwoPaneLayout()` / `useNavigationRail()` for adaptive layouts where appropriate.
- Lists use `LazyColumn` with `fillMaxSize()` and padding from `HazeScaffold` when
  `scrollState = null`.
- Placeholder/empty states use a 64 dp tinted shape container with an icon and
  `titleMedium`/`bodyMedium` text (see `History` placeholder and `DataUsage` states).
- Screens avoid full-screen loading spinners: keep the screen layout visible and retain previous
  content during refreshes. Data Usage shows its table layout immediately with `—` placeholders
  during the initial load.
- Buttons use tonal or filled Material buttons with rounded shapes and small icon + label rows.
- Haptics are used for long-press/context-click feedback on primary actions.

## Data Usage table

- Table columns: Date (left aligned, distinguishable `primaryContainer`) and right-aligned
  Mobile (`surfaceContainerLow`), WiFi (`tertiaryContainer`), Total (`secondaryContainer`).
- Header row: `primary` background with `onPrimary` SemiBold text.
- Row order: 30 daily rows (Today + previous 29 days, newest first), then **Last 7 Days** and
  **Last 30 Days** summary rows (SemiBold `titleSmall` with stronger `secondaryContainer`/
  `surfaceContainerHigh` cells), then the fixed **This Month** footer.
- Summary footer: **This Month** with stronger role colors (`primary`, `tertiary`, `secondary`)
  to distinguish it from daily and period rows.
- Equal row height (44 dp), small cell corners, subtle gaps between cells and rows, no gradients
  or shadows.
- Minimum table width 360 dp; if the viewport is narrower, the header, rows, and footer scroll
  horizontally together via a shared `ScrollState`.
- The footer stays pinned below the `LazyColumn`, above navigation/safe-area padding, so it does
  not overlap the last row.

## Accessibility and responsiveness

- Text uses `maxLines = 1` with ellipsis where column width is constrained.
- Touch targets and buttons follow Material defaults (minimum ~48 dp where interactive).
- Support portrait and landscape; wide screens receive more column space rather than extra
  decoration.
- Use string resources for all user-facing text.
