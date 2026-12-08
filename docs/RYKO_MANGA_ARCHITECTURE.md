# Ryko Manga — Architecture & Implementation Plan

Target repository: `akiraa14200/9tail`
Target branch: `mihon-reader`
Status: planning baseline; no application source files changed by this document.

## Product definition

Ryko Manga is an AniList-connected manga, manhwa and manhua discovery, tracking and reading app for Android.

- AniList is the catalogue, metadata and user-library/progress authority.
- The Mihon-derived reader integration is responsible for extension discovery, source search, chapter retrieval and reading.
- The user explicitly chooses a source after the app searches all compatible installed extensions. The app must not silently pick a source.
- Reading progress is synchronized to AniList automatically after a chapter is marked complete, with retry and conflict-safe behavior.
- The UI is native Jetpack Compose using official Material 3 Expressive APIs, not a WebView imitation.

## Current repository baseline (audited on 2026-12-08)

The `mihon-reader` branch currently points to the same starting commit as `main` (`252909a7992a13ad593dffeb88ecbe891d39e511`). The branch contains a small Android GeckoView browser:

- Android Gradle Plugin 8.7.3; Gradle wrapper is not present in the tracked tree.
- Java 17; compile SDK 35; min SDK 26; target SDK 35.
- A single `:app` module.
- `:app` currently depends on GeckoView 139.0.20250609112858.
- Main application UI is implemented in Java in `BrowserActivity.java`, with a Kotlin `App.kt`.
- The current GitHub Actions workflow builds APKs on pushes to `main` and manual dispatch; it does not currently run for pushes to `mihon-reader`.

This is a browser baseline, not an existing Mihon reader integration. Do not assume extension APIs or reader modules already exist in this repository.

## Target architecture

Use a modular, testable architecture. Introduce modules incrementally; do not perform a large unverified rewrite in one commit.

### Proposed modules

- `:app`: Android entry point, navigation host, dependency wiring, app lifecycle.
- `:core:designsystem`: Ryko theme, Material 3 Expressive components, typography, shapes, icons and reusable UI.
- `:core:model`: shared domain models and identifiers.
- `:core:network`: HTTP client, connectivity handling and network policy.
- `:data:anilist`: AniList GraphQL client, OAuth/session handling, catalogue and list repositories.
- `:domain`: use cases for catalogue, library, title matching, source search, reading progress and sync.
- `:reader:api`: app-facing interfaces for source discovery, source search, manga details, chapters and page streams.
- `:reader:mihon`: isolated adapter/integration around audited Mihon-derived engine and extension APIs.
- `:data:local`: Room database, migrations, cache and durable sync queue.
- `:feature:home`, `:feature:discover`, `:feature:library`, `:feature:updates`, `:feature:details`, `:feature:sourcepicker`, `:feature:reader`, `:feature:settings`: Compose feature UI.

The exact module split may be adjusted after inspecting the pinned Mihon source tree and its Gradle dependency graph. Keep the app-facing `:reader:api` stable so the UI does not depend directly on Mihon implementation classes.

## Main user journeys

### 1. First launch and AniList connection

1. Show Ryko onboarding and explain the optional AniList connection.
2. Allow browsing public catalogue data without signing in where the API permits.
3. Connect the user's AniList account using AniList's supported OAuth flow.
4. Store tokens using Android secure storage practices; never commit credentials or embed a private client secret in the APK.
5. Fetch the user's manga lists and sync state.

### 2. Catalogue and discovery

- Fetch manga catalogue entries from AniList GraphQL.
- Support manga, manhwa and manhua through AniList's available format, country-of-origin, genre and tag metadata. Do not invent a distinct AniList media type where none exists.
- Provide trending, popular, top-rated, recently updated where supported by the API, genres, search and filters.
- Cache catalogue responses and images; expose loading, empty, offline and error states.
- Preserve AniList IDs as stable identity. Titles and cover URLs are metadata, not unique keys.

### 3. Details and library

A details page should show cover, title variants, synopsis, format/origin metadata, genres/tags, score, status, chapter/volume information when provided, and the user's list status/progress.

Library statuses should map to AniList's supported manga list statuses. The app should not invent statuses that cannot be represented remotely; local-only labels can be layered on top if clearly distinguished.

### 4. Read button and extension search

When the user taps **Read**:

1. Resolve the AniList entry's primary title, romaji title, English title and all available synonyms.
2. Query every compatible extension currently installed/enabled in Ryko, concurrently with bounded concurrency and cancellation.
3. Normalize candidate titles (case, punctuation, whitespace, diacritics and common separators); score exact and alternate-title matches above partial matches.
4. Return all plausible matches grouped by extension/source, including source name and language when available.
5. Display results in a source picker. The user chooses the source and matching manga entry.
6. Persist the chosen mapping (AniList media ID + extension/source ID + source manga ID + matched title) so later reads can reopen it without searching again. Allow re-search/change source.
7. If no result is found, show a clear empty state and allow retry after extension changes.

Do not claim support for every extension on the internet. Support only extensions that are installed and compatible with the pinned engine/API version. Extension installation, repository trust, signing, compatibility and update behavior must be designed and security-reviewed. Treat extension code and remote source content as untrusted.

### 5. Reader and chapter progress

- Reader UI supports vertical and horizontal reading modes where the engine/source supports them, page navigation, zoom, fit options, brightness/theme controls and chapter navigation.
- Store local chapter history and last-read page/chapter.
- Mark a chapter complete only on an explicit completion event or well-defined reader completion rule; do not sync every page transition as a completed chapter.
- Maintain a mapping from source chapter to AniList media ID and chapter number. Source chapter numbering can differ, be decimal, include specials, or be missing; preserve source identity and require safe mapping rather than guessing.
- Where chapter numbering cannot be mapped reliably to AniList progress, retain local progress and ask for correction instead of sending a wrong number.

### 6. Automatic AniList synchronization

- After a chapter completion event, enqueue an idempotent progress update for the associated AniList media ID.
- Sync the highest confirmed chapter progress; do not decrease remote progress because of stale local events.
- Use a durable local outbox/queue with retry, backoff, connectivity awareness and visible sync state.
- Avoid duplicate writes for the same completion event.
- Respect user edits made on AniList or another client. Refresh remote state before resolving conflicts; never silently overwrite a higher remote progress value.
- Sync list status only when a clear user action or configured rule justifies it.
- If AniList is disconnected, continue local reading and queue pending updates until reconnect.
- Provide a manual retry and a last-sync/error indicator in the title details/library.

## Material 3 Expressive design system

Use Jetpack Compose and the official AndroidX Material 3 Compose library and APIs. Verify the selected Material 3 Expressive components against the project's actual dependency version before implementation; do not copy sample APIs from a different release.

Design direction:
- Native dark-first theme with dynamic color support where appropriate.
- Expressive typography, shapes, motion and adaptive layouts.
- Bottom navigation for Home, Discover, Library and Updates; Settings reachable from profile/app controls.
- Large cover-led cards, compact list modes, clear reading progress and prominent Read action.
- Accessibility: content descriptions, adequate contrast, scalable text, keyboard/focus support and touch targets.
- UI state must be driven by ViewModels/StateFlow and survive configuration changes.

## Security, licensing and policy checks

Before importing Mihon-derived code:
- Pin a specific upstream commit/tag and record the source URL.
- Audit its license and all transitive module licenses; preserve required notices and attribution.
- Identify which modules are actually needed; avoid copying unrelated app UI or modules.
- Review extension loading, signing/trust, repository metadata and network permissions.
- Do not bundle third-party extension repositories by default without an explicit trust and compliance decision.
- Never log OAuth tokens or store them in plain text.
- Use HTTPS and validate remote URLs/content types where applicable.

## Implementation sequence and acceptance criteria

### Phase 0 — Baseline and build pipeline
- Confirm the branch and protect unrelated branches.
- Add CI trigger for `mihon-reader` without changing the behavior of existing `main` builds.
- Record current APK build result before large migrations.
- Acceptance: reproducible baseline build and branch-specific CI.

### Phase 1 — Compose and Material 3 Expressive foundation
- Add Compose compiler/plugin configuration compatible with the existing Kotlin/AGP toolchain.
- Add official Material 3 dependency and create `:core:designsystem`.
- Replace the browser launcher screen with a minimal Compose shell only after a buildable migration commit is ready.
- Acceptance: app launches to native Compose navigation; no GeckoView browser UI remains in the primary product flow.

### Phase 2 — AniList data and account
- Implement GraphQL models, repository, OAuth, secure token persistence and Room cache.
- Build Home, Discover, Details and Library screens using fake repository tests first, then live API.
- Acceptance: catalogue search works; signed-in user lists load and edits are reflected safely.

### Phase 3 — Reader engine integration spike
- Pin and audit Mihon upstream source; map module/dependency compatibility to this Android project.
- Integrate the smallest reader/extension runtime slice behind `:reader:api`.
- Resolve package, Kotlin, Compose, Gradle and SDK conflicts before adding UI features.
- Acceptance: a known compatible installed extension can be enumerated and queried in an instrumented test; no reader internals leak into feature modules.

### Phase 4 — All-source search and source picker
- Implement bounded parallel search, cancellation, title aliases, normalization, matching scores and persisted source mappings.
- Acceptance: all installed compatible extensions are queried; results are displayed; user selection is required; failed sources do not cancel successful results.

### Phase 5 — Reader and local progress
- Integrate chapter/page loading, reader controls, local history and chapter completion events.
- Acceptance: user can open a selected source and read a chapter; progress survives app restart.

### Phase 6 — AniList auto-sync
- Implement durable sync queue, idempotency, conflict protection, retries and disconnected behavior.
- Acceptance: completed mapped chapter updates AniList automatically; offline completion syncs after reconnect; remote higher progress is never reduced.

### Phase 7 — Quality and release
- Add unit tests for matching, status mapping and sync conflicts; repository/API tests; reader integration tests; UI tests.
- Test fresh install, sign-in/out, offline mode, token expiry, extension failure, source mismatch, app restart and chapter specials.
- Run lint and debug/release APK builds on GitHub Actions.
- Acceptance: all required checks pass and APK artifacts are produced before calling a phase complete.

## Immediate next engineering tasks

1. Inspect the exact Mihon upstream revision and module graph; do not guess dependency coordinates.
2. Inspect the current Gradle wrapper/toolchain and make CI run on `mihon-reader`.
3. Create the Compose/design-system foundation in a small isolated commit.
4. Build and audit before starting AniList or extension integration.

## Non-goals for the first milestone

- No automatic source choice.
- No claim that every public extension is supported.
- No unreviewed extension repository bundled as trusted by default.
- No false AniList chapter progress when source numbering cannot be mapped.
- No changes to `main` or the existing music/browser branches.
