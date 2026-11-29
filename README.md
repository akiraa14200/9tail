# Velune Music + Floating Orb

This branch is a standalone Android music app. The old 9tail browser is not part of this app.

## Source

The `Velune/` directory is pinned to the exact upstream source snapshot supplied for this project:
- Upstream: https://github.com/nikhilvishwakarma00/Velune
- Commit: `3385c1301a8608ca177c7cfcba1a72d2c18259a4`

The upstream Velune source and its GPL-3.0 licence notices are preserved. This project adds a minimal orb-first launcher and an overlay controller that connects to Velune's Media3 playback service.

## Build locally

Clone with submodules enabled, or run:

```bash
git submodule update --init --recursive
python3 scripts/prepare-velune.py
cd Velune
./gradlew assembleArm64Release
```

Open the `Velune/` directory in Android Studio after running the preparation script.

## App behaviour

- Launch screen: near-black blank canvas with a single music orb.
- Tap the orb to reveal actions for enabling the floating overlay or opening the full music system.
- The floating orb can be dragged, expanded, minimised and used for previous/play-pause/next and seeking.
- The overlay controls the same Media3 session as the full Velune player.
- Android's `Display over other apps` permission is required for the floating overlay.

## Licence

Velune is licensed under GPL-3.0. Its original licence and notices remain in the upstream submodule. Distribution of a combined derivative must comply with GPL-3.0, including source-code and notice obligations.
