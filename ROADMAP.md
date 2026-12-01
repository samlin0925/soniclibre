# Roadmap

This is a plan, not a promise. SonicLibre is a volunteer project, and order and timing may change. Ideas are welcome as issues.

## 0.1.0: first public release

The features in [CHANGELOG.md](CHANGELOG.md) under "Unreleased", plus:

- [ ] Testing on more devices and streaming apps, recorded in [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md)
- [ ] Final app icon
- [ ] Native-speaker review of the translations ([docs/TRANSLATION_REVIEW.md](docs/TRANSLATION_REVIEW.md))
- [ ] Signed APK on GitHub Releases with SHA-256 checksums

## After 0.1.0

Being considered; not decided yet:

- F-Droid listing (metadata, and checking whether builds can be made reproducible)
- Export of selected custom presets (currently all are exported)
- Previous/next preset buttons in the notification
- Larger touch targets for head units
- Quick Settings tile
- Home screen widgets that follow the app's Dynamic Color setting
- Fine-tuning the built-in preset curves by listening

## Not planned

These go against the project's principles or are not possible for a regular app:

- Ads, in-app purchases, subscriptions, accounts, analytics or any network access
- Features that need root, Shizuku or ADB-granted permissions
- Android Auto and Android Automotive OS (they only allow media, navigation and communication apps of specific types)
- A built-in music player (SonicLibre works with the players you already use)
- Recording or analyzing audio to check whether the EQ works
- Google Play: not for the first version; it would need its own review of the foreground service and floating panel permissions
