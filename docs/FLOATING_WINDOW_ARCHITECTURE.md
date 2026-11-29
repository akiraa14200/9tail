# Floating Music Window Architecture

## Product contract

- The orb is shown only inside the floating window; it is not a separate system-wide bubble.
- The window has two states: collapsed orb and expanded Velune app.
- Tapping the orb expands the same window. It must not launch a second Activity or a full-screen player.
- Expanded navigation contains exactly four top-level tabs: Home, Library, Search, Settings.
- The floating window can be moved and resized.
- Playback and the existing Velune music engine continue while switching tabs or collapsing the window.
- Do not add a browser or replace Velune screens with mock screens.
- Keep upstream Velune notices and GPL-3.0 licensing.

## Current implementation audit

The current `floating-music-orb` branch is a buildable baseline, not the requested product:
- `OrbHomeActivity` is a full-screen launcher screen.
- `MusicOrbService` creates a separate system overlay orb and a simplified custom player panel.
- The expanded panel's OPEN action launches Velune `MainActivity` full-screen.
- The service controls playback through a Media3 `MediaController`, but it does not host Velune's Compose UI.

The upstream Velune `MainActivity` owns substantial app-shell state: player binding, navigation, bottom sheets, preferences, theme, permissions, and activity-scoped lifecycle work. Several screens use Hilt ViewModels. In particular, `SettingsScreen` currently obtains its `HomeViewModel` by casting the LocalContext to `ComponentActivity`. This means the full app cannot safely be placed in a plain service overlay by simply adding a `ComposeView`.

## Required refactor

1. Extract the Velune app shell from `MainActivity.setContent` into a reusable Compose host while retaining one authoritative player connection, navigation controller, theme, and shared UI state.
2. Remove Activity-only assumptions from screens that must render in the floating host. Replace direct Activity casts with explicit dependencies or lifecycle-aware composition locals.
3. Provide the overlay host with valid LifecycleOwner, ViewModelStoreOwner, and SavedStateRegistryOwner, and ensure Hilt ViewModels resolve correctly. Keep the host attached to the application process while the window is visible.
4. Render the collapsed orb and expanded Velune host inside one WindowManager window/container. Change state in place; do not launch `MainActivity` from the orb.
5. Add window drag and resize handles with persisted bounds, minimum dimensions, and safe-screen clamping. Expanded content must adapt to the current window constraints.
6. Restrict top-level navigation to Home, Library, Search, and Settings while preserving internal detail navigation reachable from those tabs.
7. Verify lifecycle cleanup, notification/foreground-service behavior, playback continuity, keyboard/input focus, back handling, and overlay permission denial.

## Acceptance checks

- Expanding the orb does not create or launch a full-screen Activity.
- The same window instance remains on screen when toggling between orb and app content.
- All four tabs display the real Velune screens and their data.
- Search, library actions, settings, and playback work inside the window.
- Resizing does not break navigation, lists, dialogs, or text input.
- Collapsing and reopening preserves the current song and does not duplicate the playback service.
- The ARM64 APK builds in CI before the change is considered complete.

## Implementation guardrail

Do not mark this feature complete based on a successful APK build alone. The current baseline workflow can pass while still implementing the wrong interaction model. Functional acceptance checks above are mandatory.
