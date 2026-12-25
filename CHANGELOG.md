# Changelog

All notable changes to Yipyip are documented in this file.

## [1.1.0]

Target minor release candidate (`versionName = 1.1.0`, `versionCode = 3`). Not yet published.

### Added
- **Native Android Picture-in-Picture (PiP):** Official API 26+ PiP support on `MainActivity` with manual PiP controls in portrait and fullscreen players, Android 12+ `setAutoEnterEnabled` / `setSeamlessResizeEnabled`, Android 8–11 `onUserLeaveHint` fallback, video-only PiP window layout, and shared ExoPlayer / `MediaSession` integration.
- **PiP Settings & Permission Controls:** Always-visible **Picture-in-Picture** switch (`pip_enabled`, independent from Background Playback) and **Manage PiP Permission** action under **App Settings → PLAYBACK**, with graceful disabled states in Kodok Preview and unsupported devices.
- **In-App Updates 1.0 (GitHub Releases):** Public GitHub Releases API checker (`releases/latest`) with numeric semantic version comparison, stable-only release filtering, deterministic APK asset selection, 24-hour automatic check rate limiting, manual **Check for Updates**, AMOLED `UpdateBottomSheet`, cancellable OkHttp download progress, SHA-256/package/`versionCode`/signing verification, and `FileProvider`-backed Android installer launch.
- **App Version Information Sheet:** Tapping **Current Version** in **App Settings → APP UPDATES** opens a dedicated `AppVersionBottomSheet` showing the Yipyip logo, installed `versionName` and `versionCode`, live update status, installed-version highlights, and **Check for Updates** without stacking sheets.
- **Search 2.1 — Load More Results:** Genuine NewPipeExtractor pagination for video search results with a compact **Load More Results** footer, duplicate protection, stale-request cancellation, preserved scroll position, and inline retry on error.
- **Activity-Based Discover Recommendations:** Local-first **Because You Watched** and **Inspired by Your Searches** shelves powered by recent meaningful watches and completed searches, with recency decay, diversity caps, deduplication, history-clearing invalidation, and a **Use activity for recommendations** toggle under Personalization Settings.

### Improved
- **Unified Yipyip Bottom-Sheet Design:** Extracted `YipyipInfoSheetScaffold` and shared header/card/button components so **About Yipyip**, **Yipyip Version**, and **Update Available** share identical corners, surface, drag handle, responsive max height, scrolling, insets, logo size, spacing, and **Done** dismiss styling.
- **Video Quality Recovery:** Added **Auto (Recommended)** to the Quality selector, preserved working streams across switches, and kept Quality settings accessible from error overlays with **Try Auto**, **Change Quality**, and **Retry**.
- **App Settings Consistency:** Removed preview host package names (e.g. `dev.kodok.shell`) from the Version sheet footer, showing an accurate `Preview environment` label when running inside Kodok.

### Fixed
- **Failed Quality-Selection Recovery:** Automatically restores the previous working stream or falls back to a compatible Auto stream with bounded retry limits and generation guards.
- **Current Version Button Behavior:** Made the entire **Current Version** row open `AppVersionBottomSheet`.
- **Kodok PiP Compatibility Errors:** Extracted PiP state and Activity operations into `PipHostController` so `.kodok/generated/KodokLauncher.kt` compiles cleanly, and replaced hidden `ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE` with public Android SDK capability checks.

## [1.0.0]

Baseline public open-source release under GPL-3.0-or-later.
- Discover with personalized recommendations, interest filtering, Trending Now kiosks, and Your Favorites shelves.
- Three-step App Onboarding and Personalization 2.0 (interests, optional topic fine-tuning, creator discovery).
- Creator Profiles with monthly horizontal video shelves, Following, and Pinned Creators.
- Library 2.0 with local custom playlists, saved videos, and watch history.
- Search 2.0 with debounced live search suggestions, recent searches, and recently watched.
- Player 2.0 with adaptive/muxed stream selection, original audio priority, portrait & landscape controls, gestures, live frame scrubbing, Player Guide, Mini Cinema Strip, and background audio playback.
