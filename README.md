# Velune Music + In-App Orb Window

This branch integrates the pinned Velune Android music app into a compact in-app window over a mock anime/manga browser home screen.

## Source

The `Velune/` directory is pinned to the upstream source snapshot:
- Upstream: https://github.com/nikhilvishwakarma00/Velune
- Commit: `3385c1301a8608ca177c7cfcba1a72d2c18259a4`

Velune's original GPL-3.0 license and notices are preserved. The app reuses Velune's existing MainActivity, navigation, Hilt graph, database, Media3 playback service, player, search, library, downloads, and settings.

## App behaviour

- Launches as a normal Android app.
- Shows a mock anime/manga browser home screen (not a real browser).
- A draggable orb stays inside the app's Compose window.
- Tapping the orb reveals the original Velune UI inside a compact, rounded glass-style panel in the same Compose window.
- Tapping the orb again collapses the music panel.
- No `SYSTEM_ALERT_WINDOW` permission, system overlay, or separate orb Activity is used.
- Music playback is handled by Velune's original Media3 service and can continue when the panel is collapsed.

## Build locally

Clone with submodules enabled, or run:

```bash
git submodule update --init --recursive
python3 scripts/prepare-velune.py
cd Velune
./gradlew assembleArm64Release
```

Open the `Velune/` directory in Android Studio after running the preparation script.

## Licence

Velune is licensed under GPL-3.0. Its original licence and notices remain in the upstream submodule. Distribution of this combined derivative must comply with GPL-3.0, including source-code and notice obligations.
