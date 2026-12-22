# YouPrem

A modern, customizable Android video-streaming experience built with Kotlin and Jetpack Compose.

**Brand:** YouPrem  
**Developer / Publisher:** Jeizi Productions

---

## Project Introduction

YouPrem is an independently developed Android video client featuring a cinematic AMOLED dark interface, local-first personalization, and public video discovery powered by NewPipeExtractor and AndroidX Media3 ExoPlayer.

The visual experience is inspired by modern media applications while maintaining its own distinct YouPrem identity. All personalization preferences, followed creators, saved videos, search history, and watch history are stored locally on the device without requiring Google or YouTube authentication.

> YouPrem is an independent project and is not an official YouTube client or affiliated with YouTube or Google.

---

## Key Features

### Video Discovery
- **Discover homepage** with an editorial, artwork-driven AMOLED dark aesthetic
- **Featured hero carousel** with swipeable slides, dynamic `FEATURED FOR YOU` / `FEATURED` labeling, and quick save/watch actions
- **Interest-based discovery** with dynamic category pills and topic shelves tailored to saved interests and subtopics
- **From Your Creators** shelf fetching public uploads from locally followed channels with bounded concurrency and caching
- **Continue Watching** shelf surfacing unfinished local playback entries with progress indicators
- **Explore Beyond Your Interests** / **Trending Now** general discovery fallback
- **Search** with recent searches, category exploration chips, and real extracted video results
- **Horizontal video shelves** reusing square-silhouette 16:9 thumbnail cards

### Personalization
- **Interest selection onboarding** offered once on first launch (skippable)
- **Creator discovery** using real public YouTube channel search
- **Local Follow / Unfollow** completely independent from YouTube account subscriptions
- **Following tab** displaying locally followed creators and linking to channel screens
- **Editable personalization settings** for updating interests, subtopics, and followed creators without restarting the app

### Video Playback
- **Integrated Watch Page** with ambient artwork atmosphere and automatic inline playback
- **Landscape fullscreen** mode with system bar handling and preserved playback session across rotation
- **AndroidX Media3 ExoPlayer** with single authoritative `PlaybackSessionViewModel` controller
- **Quality selection** across available adaptive and progressive streams
- **Original audio preference** prioritizing `ORIGINAL` audio tracks when available
- **Subtitle selection** when captions are extracted
- **Playback speed controls** (0.5x – 2.0x)
- **Video resizing** (Fit, Fill, Zoom)
- **Double-tap seeking** (10 seconds backward/forward with visual feedback)
- **Long-press temporary 2x speed** gesture
- **Drag-down 2x speed lock and unlock** gestures
- **Touch lock** overlay
- **HTTP 403 recovery** with one-attempt URL refresh followed by one-shot fallback to a distinct supported stream format
- **Minimal initial loading** showing only a centered lavender spinner until the first frame renders, with tap-to-toggle controls and 3-second auto-hide while playing

### Video Information
- **Channel screen & header** with avatars, banners, subscriber counts, and video uploads
- **Rich video descriptions** formatted cleanly via an About bottom sheet
- **Comments and replies** loaded lazily with pagination support
- **Related videos / Up Next** horizontal shelf inside the Watch Page

### Local Features
- **Saved videos** persisted locally in the Library tab
- **Recent searches** stored separately with individual removal and clear-all
- **Recently Watched / local watch history** displayed reactively in Search with playback progress indicators, individual removal, and confirmation-gated clear-all
- **Resume playback** from saved positions for unfinished non-live videos
- **Offline persistence** of interests, followed creators, saved videos, search history, and watch history

---

## Technology Stack

- **Language:** Kotlin `2.4.21` (JDK `21` toolchain, Java `17` bytecode compatibility)
- **UI:** Jetpack Compose (BOM `2025.05.00`) + Material 3 (`1.3.2`) + Material Icons Extended
- **Navigation:** Navigation Compose (`2.9.0`)
- **Architecture:** MVVM + Repository (`ViewModel`, `StateFlow`, Kotlin Coroutines `1.10.2`)
- **Playback:** AndroidX Media3 / ExoPlayer (`1.7.1`) — `exoplayer`, `dash`, `hls`, `datasource-okhttp`, `ui`
- **Extraction:** [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (`v0.27.2` via JitPack)
- **Networking:** OkHttp (`4.12.0`) shared across NewPipeExtractor, Media3, and Coil
- **Images:** Coil 3 (`3.3.0`) with OkHttp network fetcher
- **Local Storage:** Android `SharedPreferences` with JSON serialization (zero external database dependencies)
- **Desugaring:** `com.android.tools:desugar_jdk_libs_nio:2.1.5`
- **Build System:** Gradle `9.9.1` (Kotlin DSL) & Android Gradle Plugin `9.5.2`

---

## Getting Started

### Requirements
- **JDK:** JDK 21 (project uses `jvmToolchain(21)` with Java 17 source/target compatibility)
- **Android SDK:** `compileSdk 36`, `targetSdk 36`, `minSdk 26` (Android 8.0+)
- **Application ID / Namespace:** `com.jeizi.youprem`
- **App Module:** `:app`

### Clone the Repository
```bash
git clone https://github.com/jczamora-git/YouPrem-App.git
cd YouPrem-App
```

### Open in Android Studio
1. Launch Android Studio and choose **Open**.
2. Select the cloned `YouPrem-App` directory (the folder containing `settings.gradle.kts`).
3. Ensure Android Studio's Gradle JDK is set to **JDK 21**.
4. Let Gradle sync dependencies and download Android SDK components if prompted.

### Build Using the Gradle Wrapper
Ensure `ANDROID_HOME` is set or create a local `local.properties` file pointing to your Android SDK (`sdk.dir=...`).

**macOS / Linux:**
```bash
chmod +x ./gradlew
./gradlew :app:assembleDebug
```

**Windows (PowerShell):**
```powershell
.\gradlew.bat :app:assembleDebug
```

### Install the Debug APK
The debug APK is generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

Install onto a connected device or emulator with:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## GitHub Actions APK Builds

YouPrem includes a manual GitHub Actions workflow (`.github/workflows/build-apk.yml`) that builds a downloadable debug APK on GitHub-hosted `ubuntu-latest` runners.

1. Open the repository on GitHub and navigate to the **Actions** tab.
2. Select **Build YouPrem APK** from the workflows list.
3. Click **Run workflow**.
4. Select the **`main`** branch.
5. Wait for the **Assemble Debug APK** job to complete.
6. Open the successful workflow run and download the **`YouPrem-Debug-APK`** artifact.
7. Extract the downloaded `.zip` archive to retrieve the `.apk` file.
8. Transfer and install the debug APK on your Android device (enable installing from unknown sources if prompted).

> **Note:** The artifact is a **debug APK** intended for development and testing only—it is not a signed production release.

---

## Project Structure

```text
.
├── .github/
│   └── workflows/
│       └── build-apk.yml          # Manual GitHub Actions debug APK builder
├── app/
│   ├── build.gradle.kts           # Android app module configuration & dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/               # Android resources
│       │   └── java/com/jeizi/youprem/
│       │       ├── core/          # Design system, navigation & floating dock, networking
│       │       ├── data/          # NewPipeExtractor setup, local stores, models, repository
│       │       ├── feature/       # Discover, Search, Following, Library, Channel, Personalization, Watch
│       │       └── player/        # Media3 ExoPlayer controller, stream selector & player UI
│       └── test/                  # Unit tests
├── gradle/
│   ├── libs.versions.toml         # Version catalog
│   └── wrapper/                   # Gradle Wrapper JAR & properties
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── settings.gradle.kts
└── README.md
```

---

## Current Development Status

YouPrem is under **active development** (`versionName 0.1.0`, `versionCode 1`).

### Known Limitations
- **Upstream HTTP 403 / stream errors:** Certain YouTube video streams may return HTTP 403 or expire upstream. YouPrem performs one URL refresh and one distinct format fallback, but if all extracted formats are rejected upstream, playback cannot proceed.
- **Extractor dependency:** Changes to YouTube's backend or bot/verification challenges (HTTP 429 / reCaptcha) can affect extraction until NewPipeExtractor is updated.
- **Subtitles availability:** Available subtitle tracks depend on what NewPipeExtractor extracts for a given video.
- **No account login or sync:** Google/YouTube authentication, account subscriptions, memberships, and age-restricted videos requiring login are not implemented.
- **Local-first personalization:** Interests, followed creators, saved videos, search history, and watch history exist strictly on-device.

---

## Planned Features

These items are planned for future development and are **not** yet implemented:
- Continued discovery and ranking improvements
- Player reliability and stream-recovery improvements
- Floating mini-player
- Background playback
- Expanded local library features

---

## Acknowledgments

YouPrem builds on the work of open-source projects including:
- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (external Gradle dependency, licensed under **GPL-3.0-or-later**)
- [AndroidX Media3 / ExoPlayer](https://developer.android.com/media/media3)
- [Jetpack Compose & Material 3](https://developer.android.com/compose)
- [OkHttp](https://square.github.io/okhttp/)
- [Coil](https://coil-kt.github.io/coil/)

YouPrem is developed independently by Jeizi Productions and has no official affiliation with YouTube or Google. No project license file has been added yet pending explicit owner selection; third-party dependencies remain governed by their respective licenses.
