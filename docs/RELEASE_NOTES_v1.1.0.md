# Yipyip v1.1.0 — A Better Way to Watch

> **Release Candidate Notes** (Draft — do not publish until CI, signed release APK, and on-device verification pass.)

## What's New
- **Native Android Picture-in-Picture (PiP):** Keep videos playing in a system-managed floating window with manual controls in portrait/fullscreen players, Android 12+ auto-entry, and Android 8–11 fallback.
- **PiP Settings & Permission Controls:** Always-visible **Picture-in-Picture** switch (independent from Background Playback) and **Manage PiP Permission** shortcut under **App Settings → PLAYBACK**.
- **In-App Updates via GitHub Releases:** Checks published stable releases, compares semantic versions numerically, verifies downloaded APKs (SHA-256, package ID, `versionCode`, signing compatibility), and launches Android's system installer.
- **App Version Sheet:** Tapping **Current Version** opens a dedicated **Yipyip Version** bottom sheet with installed version/build metadata, live update status, installed-version highlights, and **Check for Updates**.
- **Search Load More Pagination:** Continue browsing real NewPipeExtractor search pages with duplicate filtering, preserved scroll position, and inline retry.
- **Activity-Based Discover Recommendations:** Optional **Because You Watched** and **Inspired by Your Searches** shelves powered strictly by local watch/search history, with a **Use activity for recommendations** toggle.

## Improvements
- Unified **About Yipyip**, **Yipyip Version**, and **Update Available** onto a shared `YipyipInfoSheetScaffold` design system (matching corners, surface, drag handle, spacing, responsive max height, and **Done** button).
- Added **Auto (Recommended)** to the Quality selector and transient feedback banners when quality adjusts automatically.
- Replaced preview host package names with a subtle `Preview environment` indicator inside Kodok.

## Fixes
- Improved video quality switching with bounded automatic recovery (**Try Auto**, **Change Quality**, and **Retry** remain accessible on error).
- Fixed the unresponsive **Current Version** row in App Settings.
- Fixed Kodok Preview PiP compilation errors via `PipHostController` and public Android SDK capability checks.

## Installation
- Official stable APK asset filename: `Yipyip-v1.1.0.apk`
- Application ID: `com.jeiziproductions.yipyip` (`versionCode = 3`)
- Requires Android 8.0+ (API 26+).
- Debug CI artifacts (`Yipyip-debug`) are for testing only and cannot replace a differently signed stable release in-place.

## Known Limitations
- Release keystore signing is not yet configured in GitHub Actions; a signed `Yipyip-v1.1.0.apk` must be built with a persistent release signing identity before publishing.
- PiP `sourceRectHint` and standalone on-device verification across Android 8–11 and Android 12+ remain pending.
- Local Gradle compilation and unit tests were not executed in this environment; verify via **Yipyip Android CI** on GitHub.
