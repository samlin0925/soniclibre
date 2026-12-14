# Changelog

All notable changes to SonicLibre are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
The release workflow copies the section for each version into the GitHub Release notes.

## [Unreleased]

### Added

- Bass and treble controls (±12 dB shelves) and left/right balance, in a new "Tone and balance" card on the Equalizer screen and under "Adjust (dB)" in the floating panel. They work on top of the band curve, so switching presets leaves them as they are, and with "Remember EQ for each output device" each device keeps its own. Balance needs the dynamics processing engine (Android 9 and later) and a stereo output; with the device's own equalizer, bass and treble are folded into its bands, which follows them only roughly.

### Changed

- The floating panel no longer has a "Hide button" action, which was easy to tap by accident and then had to be turned back on in Settings. Closing the panel always keeps the floating button. To hide the button, drag it onto the ✕ at the bottom of the screen, or use the notification or Settings.

## [0.3.0] - 2026-12-12

### Added

- Choose which custom presets to export, and save them to a file or send them through the share sheet. A single custom preset can also be shared from its menu on the Presets screen.

### Changed

- The floating panel shows the current preset, marked "(modified)" after manual changes, and opens a list of presets inside the panel. It replaces the sideways-scrolling row of preset buttons, which always started at the first preset.

### Fixed

- Opening or sharing a file into SonicLibre while it was already open could stack another copy of the screen.

### Known limitations

- Whether all-audio EQ works depends on the device and its system version. On devices without it, only players that announce their audio session are covered. Results for tested devices and apps: [docs/testing/COMPATIBILITY.md](docs/testing/COMPATIBILITY.md).
- Sharing presets has been checked up to the Android share sheet; sending to a particular app and importing the received file has not been tested.
- "Remember EQ for each output device" has been tested only with the built-in speaker.
- Android Auto and Android Automotive OS are not supported.
- All translations other than English are machine-generated and have not been reviewed by native speakers. Corrections are welcome.

## [0.2.0] - 2026-12-05

### Added

- User guide in English and Traditional Chinese (`docs/user-guide/`).
- Optional headphone correction (off by default; turn it on in Settings → Audio): import the AutoEq file for your headphones (`ParametricEQ.txt` or `FixedBandEQ.txt`). It is applied after your EQ, stays when you switch presets and can be switched off. SonicLibre bundles no AutoEq data and never downloads anything: get the file on autoeq.app in your browser, then import it, or open or share the downloaded file with SonicLibre (you confirm before it is applied). The card shows when the file was imported and the file's date; importing the file again tells you whether AutoEq updated it ("no update", or what changed in the preamp and filters).
- Optional "Remember EQ for each output device": Bluetooth and wired headphones, USB audio and the speaker each keep their own EQ, preset and headphone correction, and SonicLibre switches when the output changes.
- Quick Settings tile to turn the equalizer on and off; a long press opens the app.

### Fixed

- Changing the app language in Android's system settings could leave the language row in SonicLibre's settings showing the previous language.

### Known limitations

- Whether all-audio EQ works depends on the device and its system version. SonicLibre detects what it can and tells you; on devices without it, only players that announce their audio session are covered. Results for tested devices and apps: [docs/testing/COMPATIBILITY.md](docs/testing/COMPATIBILITY.md).
- Android does not tell apps which device is playing media, so per-device EQ follows the connected output that normally takes over (Bluetooth, then USB, then wired headphones, then HDMI, then the speaker). Calls are not covered.
- So far "Remember EQ for each output device" has been tested only with the built-in speaker; switching between Bluetooth, USB and wired outputs has not been tested on a real device yet. Please report problems.
- On Android 14 and later the system may not let the Quick Settings tile start SonicLibre in the background; the tile then opens the app instead.
- Android Auto and Android Automotive OS are not supported.
- All translations other than English are machine-generated and have not been reviewed by native speakers. Corrections are welcome.

## [0.1.0] - 2026-12-02

First public version.

### Added

- System-wide equalizer that runs in the background: applied to the device's global output when the device supports it, with a fallback to apps that announce their audio session. The app always shows where the EQ is actually applied, and asks you to confirm all-audio support once by listening.
- 5 or 10 bands with DynamicsProcessing (Android 9 and later) or the device's Equalizer (Android 8), with preamp, limiter, Bass Boost and Virtualizer where the device supports them.
- Built-in presets, custom presets, and JSON import and export of custom presets.
- Persistent notification with EQ on/off, floating panel and stop controls.
- Floating panel over other apps, with a draggable button that can be dismissed by dragging it to the bottom of the screen.
- Two home screen widgets (2×1 switch and 4×2 controls).
- Optional start after restart, and guidance for battery optimization and manufacturer auto-start settings.
- Adaptive layout for phones, tablets and wide, short head unit screens.
- Nine languages: English, Traditional Chinese, Simplified Chinese, Japanese, Korean, Spanish, French, German and Brazilian Portuguese, with an in-app language setting.
- About screen with license, original author attribution and third-party licenses.

### Known limitations

- Whether all-audio EQ works depends on the device and its system version. SonicLibre detects what it can and tells you; on devices without it, only players that announce their audio session are covered.
- Android Auto and Android Automotive OS are not supported.
- All translations other than English are machine-generated drafts awaiting native review.
