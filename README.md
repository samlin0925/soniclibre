# SonicLibre

A free, open-source system-wide equalizer for Android phones, tablets and Android head units.

[繁體中文](README.zh-TW.md)

**New to SonicLibre?** Read the [user guide](docs/user-guide/en.md).

SonicLibre runs in the background and shapes the sound of whatever you are listening to. You don't need to pick a player first: open the app and adjust the EQ. No ads, no in-app purchases, no account, no internet permission, and it does not collect any data.

> **Status:** early release. Tested on one device so far (Xiaomi 14T Pro, Android 16). [Download the APK](#download-and-verify) or [build it from source](#build-from-source). Not on F-Droid or Google Play yet.

## Features

- **All audio first.** SonicLibre applies the equalizer to the device's global output when the device supports it, and falls back to apps that announce their audio session when it does not. It always shows where the EQ is actually applied.
- **Equalizer:** 5 or 10 bands (DynamicsProcessing on Android 9+, the device's Equalizer on Android 8), preamp, limiter, bass and treble, left/right balance, Bass Boost and Virtualizer where the device supports them.
- **Presets:** built-in curves, your own presets, and JSON import and export.
- **Headphone correction:** import the [AutoEq](https://autoeq.app) file for your headphones; it is applied after your EQ and kept when you switch presets.
- **EQ for each output device** (optional): Bluetooth and wired headphones, USB audio and the speaker each keep their own EQ, and SonicLibre switches automatically.
- **Quick controls:** a notification, a Quick Settings tile, a floating panel over other apps, and two home screen widgets.
- **Start after restart** (optional), useful on head units that start with the car.
- **Adaptive layout** for phones, tablets and wide, short head unit screens.
- **Nine languages:** English, 繁體中文, 简体中文, 日本語, 한국어, Español, Français, Deutsch, Português (Brasil).

## Requirements and limitations

- Android 8.0 (API 26) or later. No Google Play Services needed.
- **Whether all-audio EQ works depends on the device.** Android lets apps request it, but some manufacturers ignore or limit it. SonicLibre checks what it can and asks you to confirm once by listening; it never records audio to check.
- In fallback mode, only players that announce their audio session are covered (Spotify does, YouTube does not). Start SonicLibre before playing, or pause and play again.
- Android Auto and Android Automotive OS are not supported. SonicLibre works on head units that run regular Android.
- Battery savers from some manufacturers can stop background apps. The app links to the relevant settings.

See [PRIVACY.md](PRIVACY.md) for permissions and data handling (in Traditional Chinese).

## Download and verify

Signed APKs are on the [GitHub Releases](https://github.com/samlin0925/soniclibre/releases) page, each with a `.sha256` checksum file. Debug builds you make yourself cannot be updated to a release build (or the reverse) without uninstalling first, because they are signed differently.

To check a download:

```sh
sha256sum -c SonicLibre-vX.Y.Z.apk.sha256          # Windows: Get-FileHash SonicLibre-vX.Y.Z.apk -Algorithm SHA256
apksigner verify --print-certs SonicLibre-vX.Y.Z.apk  # apksigner is in the Android SDK build-tools
```

The `Signer #1 certificate SHA-256 digest` must be:

```
b1e37d4be95a371ce26e6443eacc552823ee750cf1dee5b4f82fe518aeeab54e
```

## Build from source

You need JDK 17 or later (the project uses Temurin 21) and the Android SDK with platform 37.

```sh
git clone <repository-url>
cd soniclibre
./gradlew assembleDebug        # Windows: .\gradlew.bat assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Other useful tasks:

| Task | What it does |
|---|---|
| `./gradlew test` | Unit tests |
| `./gradlew lint` | Android Lint (missing translations are errors) |
| `./gradlew connectedDebugAndroidTest` | Instrumented tests on a connected device or emulator |
| `./gradlew assembleRelease` | Release build (unsigned unless a signing key is configured, see [docs/release/RELEASE.md](docs/release/RELEASE.md)) |

## Install on an Android head unit (sideloading)

Most head units have no Google Play, so you install the APK directly:

1. Copy the APK to a USB drive or the head unit's storage.
2. Open it with the head unit's file manager and allow installing from that app when asked ("Install unknown apps").
   If there is no file manager, enable USB debugging (or wireless debugging) and run `adb install app-debug.apk` from a computer.
3. Open SonicLibre once. Android only sends the "boot completed" event to apps that have been opened at least once.
4. In SonicLibre, go to **Settings**, turn on **Start after restart** if you want it to run every time the car starts, and follow **Keep SonicLibre running** to turn off battery optimization for it.

## Contributing

Bug reports, device test results and translation fixes are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md), the [roadmap](ROADMAP.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). Please report security issues privately as described in [SECURITY.md](SECURITY.md). Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## License

Copyright (C) 2026 Sam Lin

SonicLibre is free software, licensed under the [GNU General Public License v3.0 or later](LICENSE) (`GPL-3.0-or-later`). You may use, study, share and change it. If you distribute a modified version, you must publish its source code under the same license.

[NOTICE](NOTICE) adds terms under Section 7 of the GPL:

- Copies and modified versions must keep the attribution "Original author: Sam Lin" and the copyright notice in the app's About screen and in the NOTICE file.
- Modified versions must be marked as changed, must not be presented as the original SonicLibre, and must not use the author's name to promote them.

Third-party components (AndroidX, Kotlin, kotlinx, Okio, Material Icons and others under Apache 2.0; Protocol Buffers under BSD 3-Clause) are listed in [NOTICE](NOTICE). Every source file has an SPDX header, and the repository follows the [REUSE](https://reuse.software) specification.

## Contact

Feedback: use **Settings > About SonicLibre > Contact and feedback** in the app. Bug reports and feature requests: [GitHub Issues](https://github.com/samlin0925/soniclibre/issues). Questions: [GitHub Discussions](https://github.com/samlin0925/soniclibre/discussions/categories/q-a).
