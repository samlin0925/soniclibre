# Roadmap

This is a plan, not a promise. SonicLibre is a volunteer project, and order and timing may change. Ideas are welcome as issues.

## 0.1.0: first public release

The features in [CHANGELOG.md](CHANGELOG.md) under "0.1.0", plus:

- [ ] Testing on more devices and streaming apps, recorded in [docs/testing/COMPATIBILITY.md](docs/testing/COMPATIBILITY.md)
- [x] Final app icon
- [ ] Native-speaker review of the translations ([docs/translation/TRANSLATION_REVIEW.md](docs/translation/TRANSLATION_REVIEW.md))
- [ ] Signed APK on GitHub Releases with SHA-256 checksums

## After 0.1.0

Planned:

- F-Droid listing (metadata, and checking whether builds can be made reproducible)

Done for the next release (see [CHANGELOG.md](CHANGELOG.md) under "Unreleased"):

- Quick Settings tile to turn the equalizer on and off
- Per-output-device EQ
- Headphone correction from AutoEq files the user imports

Being considered; not decided yet:

- Export of selected custom presets (currently all are exported)
- Larger touch targets for head units, after testing in cars
- Fine-tuning the built-in preset curves by listening

## Not planned

These go against the project's principles or are not possible for a regular app:

- Ads, in-app purchases, subscriptions, accounts, analytics or any network access
- Features that need root, Shizuku or ADB-granted permissions
- Android Auto and Android Automotive OS (they only allow media, navigation and communication apps of specific types)
- A built-in music player (SonicLibre works with the players you already use)
- Recording or analyzing audio to check whether the EQ works
- A bundled headphone database: the AutoEq results do not state a license for redistribution, so users import the file for their own headphones instead
- Google Play: not for the first version; it would need its own review of the foreground service and floating panel permissions
