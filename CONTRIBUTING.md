# Contributing to SonicLibre

Thanks for helping. SonicLibre is a free, open-source system-wide equalizer for Android. This guide covers how to set up the project, the rules every change follows, and how to help with translations.

By contributing, you agree that your contribution is licensed under the [GNU GPL v3.0 or later](LICENSE), the same license as the project, including the additional terms in [NOTICE](NOTICE).

## Ground rules

These are fixed for the project. A pull request that breaks one of them will not be merged:

- Free: no paid features, in-app purchases, ads, subscriptions or accounts.
- No `INTERNET` permission, no analytics, tracking or crash-reporting SDKs, no Google Play Services.
- No root, Shizuku, ADB-granted permissions, `AccessibilityService`, `NotificationListenerService` or audio recording.
- The app must never claim the EQ is applied when it cannot know that. See "Requirements and limitations" in the [README](README.md).
- Third-party code and assets must be compatible with GPL-3.0 (Apache-2.0, MIT and BSD are; GPL-2.0-only is not) and listed in [NOTICE](NOTICE).

For a larger change or a new feature, open an issue first so we can agree on the approach. [ROADMAP.md](ROADMAP.md) lists what is planned and what is out of scope.

The reasons behind past design decisions are recorded in [.ai/CONTEXT.md](.ai/CONTEXT.md) (in Traditional Chinese). The `.ai/` folder holds the maintainer's notes for AI coding assistants; you do not need to read it to contribute.

## Development environment

| Tool | Version |
|---|---|
| JDK | 17 or later to run Gradle (the project uses Temurin 21) |
| Android SDK | Platform `android-37.2`, Build Tools 36.0.0 |
| Gradle | Use the wrapper (`./gradlew`); do not install Gradle separately |

Android Studio works, but is not required; the project is also developed in VS Code with the command line.

```sh
./gradlew assembleDebug      # build the debug APK (Windows: .\gradlew.bat)
./gradlew installDebug       # install on a connected device (package com.soniclibre.app.debug)
./gradlew test               # unit tests
./gradlew lint               # Android Lint; missing translations are errors
./gradlew connectedDebugAndroidTest   # instrumented tests on a device or emulator
./gradlew :app:checkLicense --no-configuration-cache   # dependency license check
```

The debug build can be installed next to a release build. It also has **Settings → Developer tools** with a test signal player and switches to simulate unsupported devices.

Before opening a pull request, run:

```sh
./gradlew assembleDebug test lint
reuse lint                   # https://reuse.software, install with: pipx install "reuse[charset-normalizer]"
```

CI runs the same checks, plus a release build and the dependency license check.

## Code style

- Kotlin official style (`kotlin.code.style=official`, see `.editorconfig`).
- Architecture: MVVM with unidirectional data flow. ViewModels expose UI state as `StateFlow`. UI code never calls `AudioEffect` or DataStore directly.
- Pure logic goes in `domain/`, does not depend on the Android framework, and has unit tests.
- Never assume the number of bands, gain range or effect support; read them from the API.
- All UI text goes in `strings.xml`, never hard-coded.
- Code comments are in English.
- Every new source file starts with an SPDX header:

  ```kotlin
  // SPDX-FileCopyrightText: 2026 Your Name
  // SPDX-License-Identifier: GPL-3.0-or-later
  ```

## Dependencies

Keep dependencies few. When a pull request adds one, explain in its description:

- what it is for and why the platform or an existing dependency is not enough;
- its license (it must be GPL-3.0 compatible);
- that it works without network access and without Google Play Services.

Versions live in `gradle/libs.versions.toml`, and only stable versions are used. CI fails if a dependency shipped in the APK has a license outside [config/allowed-licenses.json](config/allowed-licenses.json). Add new components to [NOTICE](NOTICE) and to the third-party list on the About screen.

## Commits

Use [Conventional Commits](https://www.conventionalcommits.org/):

```
feat(overlay): snap the floating button to the nearest edge
fix(service): stop instead of crashing when restart is refused
docs: explain head unit sideloading
```

Common types: `feat`, `fix`, `docs`, `test`, `refactor`, `build`, `ci`, `chore`. Keep each commit to one logical change. For user-visible changes, add a line under **Unreleased** in [CHANGELOG.md](CHANGELOG.md).

## Testing on devices

Audio effect behavior differs between manufacturers, so unit tests are not enough for changes to the audio engine, the service or the floating panel. In the pull request, say which devices and Android versions you tried and what you could not test. [docs/MANUAL_TEST_CHECKLIST.md](docs/MANUAL_TEST_CHECKLIST.md) lists the manual checks. Reports for devices and apps in [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md) are very welcome.

## Translations

SonicLibre ships in nine languages: English (source), Traditional Chinese, Simplified Chinese, Japanese, Korean, Spanish, French, German and Brazilian Portuguese. Most translations are machine-generated drafts waiting for a native speaker's review, so corrections are the most useful contribution.

- Strings are in `app/src/main/res/values-<lang>/strings.xml` (English in `values/`).
- [docs/GLOSSARY.md](docs/GLOSSARY.md) fixes how key terms are translated. Please follow it, or propose a change to it.
- [docs/TRANSLATION_REVIEW.md](docs/TRANSLATION_REVIEW.md) tracks which languages have been reviewed.
- Keep placeholders such as `%1$s` and `%1$d`, and keep text short: German and French often overflow buttons, the floating panel and the notification.
- A new string must be added to all nine files at the same time; Lint fails otherwise. If you cannot translate it, copy the English text and say so in the pull request.
- Adding a new language also needs `locales_config.xml` and the language list in the app. Please open an issue first.

## Version numbers

- Versions follow [Semantic Versioning](https://semver.org/) (`MAJOR.MINOR.PATCH`). Git tags are `vX.Y.Z`, or `vX.Y.Z-rc.N` for pre-releases.
- `versionName` in `app/build.gradle.kts` must equal the tag without the `v` (for example `0.1.0` or `0.1.0-rc.1`); the release workflow checks this.
- `versionCode` goes up by 1 for every APK that is published, including pre-releases, and is never reused or lowered. Android refuses to update an app to a lower `versionCode`.

Releases are made by the maintainer; the procedure is in [docs/RELEASE.md](docs/RELEASE.md).

## Reporting problems

- Bugs and ideas: open an issue using the templates.
- Security vulnerabilities: do not open a public issue; see [SECURITY.md](SECURITY.md).
- Conduct: this project follows the [Code of Conduct](CODE_OF_CONDUCT.md).
