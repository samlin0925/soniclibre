# Roadmap

This is a plan, not a promise. SonicLibre is a volunteer project, and order and timing may change. Ideas are welcome as issues.

## 0.1.0: first public release

The features in [CHANGELOG.md](CHANGELOG.md) under "0.1.0", plus:

- [ ] Testing on more devices and streaming apps, recorded in [docs/testing/COMPATIBILITY.md](docs/testing/COMPATIBILITY.md)
- [x] Final app icon
- [ ] Signed APK on GitHub Releases with SHA-256 checksums

## 0.2.0

See [CHANGELOG.md](CHANGELOG.md) under "0.2.0":

- [x] Quick Settings tile to turn the equalizer on and off
- [x] Per-output-device EQ
- [x] Optional headphone correction from AutoEq files the user imports
- [ ] Testing these on real devices

## After 0.2.0

Planned:

- F-Droid listing (metadata, and checking whether builds can be made reproducible)
- A list of imported headphone corrections to switch between by hand, so several wired headphones (which Android cannot tell apart) or two headphones of the same model can each keep their own correction
- Left/right channel balance
- Bass and treble controls on top of the current curve
- Parametric EQ (your own frequencies and Q values), and 15 and 31 band graphic layouts
- Dynamic range compressor, for noisy places and for content with large volume differences
- Android Auto, as far as the platform allows: first test whether the EQ on the phone changes the sound while it is connected to Android Auto, then see what can be offered. Android Auto only admits certain kinds of apps on the car screen, and equalizers are currently not one of them, so a SonicLibre screen in the car may not be possible

Being considered; not decided yet:

- Loudness compensation that adds bass and treble at low media volume
- A listening test that builds a personal EQ curve (not a medical hearing test)
- Sharing presets through the Android share sheet
- Export of selected custom presets (currently all are exported)
- Larger touch targets for head units, after testing in cars
- Fine-tuning the built-in preset curves by listening

## Not planned

These go against the project's principles or are not possible for a regular app:

- Ads, in-app purchases, subscriptions, accounts, analytics or any network access
- Features that need root, Shizuku or ADB-granted permissions
- Android Automotive OS (it only allows apps of specific types, and equalizers are not one of them)
- A built-in music player (SonicLibre works with the players you already use)
- Recording or analyzing audio to check whether the EQ works
- A bundled headphone database: the AutoEq results do not state a license for redistribution, so users import the file for their own headphones instead
- Google Play: not for the first version; it would need its own review of the foreground service and floating panel permissions
