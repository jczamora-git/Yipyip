# Contributing to Yipyip

Thank you for your interest in contributing to **Yipyip**! This is a small, independent open-source Android project, and clear, focused contributions are always welcome.

## Reporting Bugs

Open an issue on **[GitHub Issues](https://github.com/jczamora-git/Yipyip/issues)** with:
- A clear title and short description
- Steps to reproduce
- Device model, Android version, and Yipyip version (`1.0.0`)
- Relevant logs (please remove any personal data or signed URLs)

## Proposing Improvements

Feel free to open an issue describing the idea and why it improves the Yipyip experience before spending time on large changes.

## Pull Requests

1. Fork the repository and create a feature/fix branch from `main`.
2. Keep changes focused and minimal — avoid unrelated refactoring.
3. Follow existing Kotlin, Jetpack Compose, and MVVM conventions.
4. Run unit tests (`./gradlew :app:testDebugUnitTest --no-daemon`) when changing logic.
5. Open a pull request summarizing what changed and how it was tested.

## Code & Licensing

- Preserve the existing `com.jeizi.youprem` Kotlin namespace unless a change is specifically required; the official Android `applicationId` is `com.jeiziproductions.yipyip`.
- Never commit `local.properties`, keystores, passwords, or API credentials.
- By contributing to Yipyip, you agree that your contributions will be licensed under the **[GNU GPL-3.0-or-later](LICENSE)** license.
