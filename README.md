<p align="center">
  <img src="branding/yipyip-logo.svg" alt="Yipyip Logo" width="84" />
</p>

<h1 align="center">Yipyip</h1>

<p align="center">
  <strong>Watch your way.</strong><br />
  An independent, open-source, local-first Android video experience.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="License" src="https://img.shields.io/badge/License-GPL--3.0--or--later-B8A9F0" />
  <img alt="Version" src="https://img.shields.io/badge/Version-1.0.0-19191E" />
  <a href="https://github.com/jczamora-git/Yipyip/actions/workflows/build-apk.yml">
    <img alt="Yipyip Android CI" src="https://github.com/jczamora-git/Yipyip/actions/workflows/build-apk.yml/badge.svg" />
  </a>
</p>

---

## About Yipyip

**Yipyip** (developed by **Jeizi Productions**) is an open-source Android video application built with Kotlin, Jetpack Compose, AndroidX Media3 ExoPlayer, and NewPipeExtractor. It focuses on a calm, AMOLED-first interface, local-first personalization without requiring a Google or YouTube account, and intuitive playback controls.

- **Application ID**: `com.jeiziproductions.yipyip`
- **Version**: `1.0.0` (`versionCode = 2`)
- **License**: GNU GPL-3.0-or-later

## Features

- **Discover & Personalization**
  - Featured cinematic hero carousel with rotation
  - In-place interest category filtering (`For You` and selected interests)
  - Local-first recommendation scoring using interests, subtopics, custom topics, followed creators, and watch history
  - **Your Favorites** — vertically stacked horizontal video shelves for up to **5 pinned creators**
  - **From Your Creators** — latest uploads aggregated across all followed creators
  - **Trending Now** — category-specific non-live trending feeds (Music, Gaming, Movies, Podcasts) with a dedicated horizontal Trending page
  - Pull-to-refresh and progressive horizontal `More` loading
- **Search 2.0**
  - Live debounced YouTube auto-suggestions via `NewPipeExtractor` (`SuggestionExtractor`)
  - Bounded in-memory suggestion cache and stale-request protection
  - Recent Searches, Recently Watched shelf, and Explore Categories
- **Creators & Library**
  - Immersive Creator Profiles with chronological monthly horizontal video shelves, Shorts, Playlists, and About tabs
  - Local Follow/Unfollow and Pin/Unpin (up to 5 favorites) synced across Discover, Your Creators, and Creator Profiles
  - Horizontal-first **Library** with Your Creators, Your Playlists (Watch Later + custom playlists), Recently Saved, and Watch History
- **Player 2.0 & Gestures**
  - Minimal portrait player (no duplicate title, single center Play/Pause, compact timeline, bottom-edge progress indicator)
  - Cloudstream-inspired landscape fullscreen player (top title + quality/audio summary, Lock, Fit/Fill/Zoom, unified staged **Playback Settings** with Apply/Cancel, right-edge **Up Next** drawer, and Help `?` button)
  - Fullscreen gesture state machine: left vertical swipe (**Brightness**), right vertical swipe (**Volume**), hold (**2× speed**), hold + drag down (**Pin 2×**), hold + drag sideways (**Precise Seeking**)
  - **Live Frame Scrubbing** via throttled ExoPlayer seeking on the existing `TextureView`
  - **Mini Cinema Strip** — floating live 16:9 mini-player above the dock with seamless playback restoration
  - **Background Audio Playback** — native Android foreground service using framework `MediaSession` & `Notification.MediaStyle` (with runtime capability detection for preview hosts)
- **Onboarding & Guides**
  - Three-screen cinematic **App Onboarding** (with existing-user protection and **Replay App Introduction**)
  - Three-step **Personalization Onboarding & Edit Preferences** (Interests → Fine-tune Topics + custom topics → Video-first Creator Discovery with Load More)
  - Fullscreen 3-slide **Player Guide** overlay + dedicated **Player Guide** and **Explore Yipyip** reference pages

> **Note**: Picture-in-Picture (PiP), offline video downloading, and account/cloud sync are not implemented in v1.0.0. Background media notifications and lock-screen controls require verification in a standalone installed APK.

## Screenshots

Screenshots will be added here prior to or alongside the first GitHub Release:

- `Discover` — *Coming soon*
- `Search` — *Coming soon*
- `Creator Profile` — *Coming soon*
- `Library` — *Coming soon*
- `Video Player` — *Coming soon*
- `Yipyip Hub` — *Coming soon*

## Installation

Official signed APK downloads will be published on **[GitHub Releases](https://github.com/jczamora-git/Yipyip/releases)** once the first release is tagged and uploaded.

In the meantime, you can build from source or inspect CI debug artifacts from **[GitHub Actions](https://github.com/jczamora-git/Yipyip/actions)**. *(Debug artifacts are for testing and are not signed production releases.)*

## Build from Source

### Requirements

- **Android Studio** (compatible with AGP `9.5.2`)
- **JDK 21** (Kotlin JVM toolchain `21`)
- **Android SDK** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **Gradle Wrapper**: `9.9.1` (included in repository)

### Steps

1. Clone the repository:
   ```bash
   git clone https://github.com/jczamora-git/Yipyip.git
   cd Yipyip
   ```
2. Open the project in Android Studio (or configure your local Android SDK path in `local.properties` — **do not commit `local.properties`**).
3. Run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest --no-daemon
   ```
4. Assemble the Debug APK:
   ```bash
   ./gradlew :app:assembleDebug --no-daemon
   ```

## Release Signing

Release keystores and passwords must **never** be committed to the repository. For future signed release builds, store signing credentials in local environment variables or encrypted GitHub Actions Secrets and keep a single permanent signing identity for `com.jeiziproductions.yipyip` so updates install cleanly.

## Technology Stack

- **Language**: Kotlin `2.4.21` & Coroutines `1.10.2`
- **UI**: Jetpack Compose (BOM `2025.05.00`), Material 3 (`1.3.2`), Navigation Compose (`2.9.0`)
- **Playback Engine**: AndroidX Media3 ExoPlayer (`1.7.1`, DASH / HLS / OkHttp DataSource / UI)
- **Content & Stream Extraction**: NewPipeExtractor (`v0.27.2`, `GPL-3.0-or-later`)
- **Networking & Images**: OkHttp (`4.12.0`), Coil (`3.3.0`)
- **Typography**: Inter Font Family (`v4.1`, SIL Open Font License 1.1)

> **Technical distinction**: **NewPipeExtractor** handles video metadata, discovery, search suggestions, and stream extraction. **AndroidX Media3 ExoPlayer** handles actual video and audio playback.

## License

Yipyip's original source code is licensed under the **[GNU General Public License v3.0 or later (GPL-3.0-or-later)](LICENSE)**. Distributed binaries and modified versions must comply with the terms of the GPL-3.0-or-later license.

See **[NOTICE.md](NOTICE.md)** for full third-party license notices and acknowledgments.

## Credits

- **Jeizi Productions** — Project development and design
- **TeamNewPipe & Contributors** — **NewPipeExtractor** core extraction technology (`GPL-3.0-or-later`)
- **Mochy Music** — Design and user-experience inspiration *(independent project; no affiliation or endorsement)*

## Disclaimer

Yipyip is an independent, open-source application and is **not** affiliated with, sponsored by, or endorsed by **YouTube**, **Google**, **TeamNewPipe**, or **Mochy Music**.
