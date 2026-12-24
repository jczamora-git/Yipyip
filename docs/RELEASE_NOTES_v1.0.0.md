# Yipyip v1.0.0 — First Official Release

> **Draft Release Notes** — No Git tag or GitHub Release has been published yet.

**Watch your way.**

Welcome to the first official release of **Yipyip**, an independent, open-source, local-first Android video experience developed by **Jeizi Productions**.

- **Application ID**: `com.jeiziproductions.yipyip`
- **Version**: `1.0.0` (`versionCode = 2`)
- **License**: GNU GPL-3.0-or-later

## Highlights

- **Discover & Personalization**: Featured hero carousel, in-place interest filtering, local watch-history-aware recommendations, and pull-to-refresh.
- **Your Favorites (Pinned Creators 2.0)**: Pin up to 5 followed creators to display vertically stacked horizontal video shelves of their latest uploads on Discover.
- **Trending Now**: Category-specific non-live trending feeds (Music, Gaming, Movies, Podcasts) with a dedicated Trending page and progressive `More` loading.
- **Search 2.0**: Live debounced YouTube auto-suggestions via `NewPipeExtractor`, Recent Searches, Recently Watched shelf, and Explore Categories.
- **Creator Profiles & Library 2.0**: Chronological monthly creator video shelves, Shorts, Playlists, About, Watch Later, custom playlists, Recently Saved, and Watch History.
- **Player 2.0**: Minimal portrait player, Cloudstream-inspired landscape fullscreen player, staged **Playback Settings** (Apply/Cancel), right-edge **Up Next** drawer, brightness/volume swipes, hold 2× / pin 2×, precise seeking, and **Live Frame Scrubbing**.
- **Mini Cinema Strip & Background Playback**: Floating live 16:9 mini-player above the dock and a native foreground `MediaSession` playback service (configurable in App Settings).
- **Onboarding & Guides**: Three-screen cinematic **App Onboarding**, three-step **Personalization Onboarding & Edit Preferences**, fullscreen 3-slide **Player Guide**, and dedicated **Player Guide** / **Explore Yipyip** reference pages.

## Installation

Official signed APK downloads will be attached to this GitHub Release once published.

> **Upgrading from prototype builds**: Because `applicationId` changed from `com.jeizi.youprem` to `com.jeiziproductions.yipyip`, v1.0.0 installs as a separate Android application. Existing data under the old package is not automatically migrated.

## Known Limitations

- Picture-in-Picture (PiP), offline video downloads, and cloud/account sync are not included in v1.0.0.
- Background playback media notifications and lock-screen controls require verification on a standalone installed APK.
- Playback availability depends on public stream responses from YouTube and `NewPipeExtractor` (`v0.27.2`).

## Credits & License

- **Jeizi Productions** — Development
- **TeamNewPipe & Contributors** — `NewPipeExtractor` (`GPL-3.0-or-later`)
- **Mochy Music** — Design and UX inspiration *(no affiliation or endorsement)*

Yipyip is licensed under **[GNU GPL-3.0-or-later](../LICENSE)**. See **[NOTICE.md](../NOTICE.md)** for full third-party notices.

*Yipyip is an independent application and is not affiliated with YouTube, Google, TeamNewPipe, or Mochy Music.*
