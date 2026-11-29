# 9tail

9tail is an Android browser built on Mozilla GeckoView (the Firefox browser engine).

## Build
Open this repository in Android Studio or use GitHub Actions → **Build 9tail Android APK**.
The workflow builds an ARM64 release APK and a debug APK.

## Music subsystem (music-system branch)
The music feature is an isolated native Android subsystem:
- Media3 ExoPlayer + MediaSessionService for playback and background controls.
- Search adapter using the iTunes Search API for catalogue metadata and official preview streams.
- Local audio import through Android's document picker.
- SQLite persistence for liked tracks, playlists, recent tracks and playlist membership.
- Playback queue, shuffle, repeat-one/repeat-all, seek controls and LRCLIB lyrics lookup.
- Album artwork retrieval and a floating Music Orb entry point in the browser.

**Streaming scope:** the initial online source exposes preview streams returned by the iTunes Search API; it does not claim to provide full-length playback from subscription services. The source interface can be extended with additional authorized providers later.

## Browser
The browser provides a GeckoView browsing surface, address/search field, navigation controls,
website catalogue, bookmarks and history.
