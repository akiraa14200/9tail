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

## Source-level findings from the pinned Velune revision

Pinned upstream revision: `3385c1301a8608ca177c7cfcba1a72d2c18259a4`.

The first reusable-host cleanup is applied by `scripts/prepare-velune.py`: it replaces the four occurrences of `hiltViewModel(context as ComponentActivity)` in SettingsScreen, VeluneSettingsScreen, AccountSettings, and VeluneAccountSettingsScreen with the owner-aware `hiltViewModel()` lookup. The preparation script asserts that all four expected occurrences were found, so an upstream source drift fails loudly rather than silently leaving a screen Activity-bound.

This is a prerequisite only. The following Activity-owned responsibilities remain in MainActivity and must be extracted or explicitly provided to the overlay host:

- The Activity binds MusicService in `onStart`, creates the single `PlayerConnection`, and unbinds in `onStop`. The overlay host must own one connection for as long as its app content is mounted, and must dispose it exactly once.
- The app shell's Compose tree uses Activity members such as `this@MainActivity`, `intent`, `window`, `lifecycleScope`, injected `database`, `downloadUtil`, and `syncUtils`.
- The shell launches runtime permission requests with `rememberLauncherForActivityResult`; a bare Service-hosted ComposeView does not automatically provide an ActivityResultRegistryOwner.
- The shell changes system-bar appearance and hides/shows status bars for a particular screen. Those window operations cannot be copied blindly into a small overlay.
- Deep-link handling, notification permission refresh, and service start/bind behavior currently live in the Activity and need clear ownership after extraction.
- Other screens also use Activity Result launchers and must be audited before claiming all Settings flows work in the overlay.

### Safe extraction order

1. Keep `MainActivity` as the conventional launcher while extracting a parameterized `VeluneAppContent` composable from its `setContent` block. Pass explicit app dependencies and host callbacks instead of reaching into Activity fields from the composable.
2. Introduce an overlay host with a real LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner, and a Hilt-compatible ViewModel factory. Validate Hilt ViewModels and navigation state before moving any screens.
3. Move the authoritative MusicService binding/PlayerConnection into a lifecycle-aware owner shared by the normal Activity and overlay host; do not create parallel player connections.
4. Add an Activity Result bridge for permission/settings flows or provide explicit host callbacks. Do not silently remove permission functionality.
5. Only after the extracted app shell renders and passes tests, connect it to the same WindowManager container as the collapsed orb and remove the old full-screen OPEN path.

Do not switch the launcher to a service overlay or delete the existing Activity before these steps are verified.
