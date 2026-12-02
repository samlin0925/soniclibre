# Security Policy

## Supported versions

Only the latest release receives security fixes. SonicLibre is not released yet; this applies from the first release.

## Reporting a vulnerability

**Please do not report security vulnerabilities in public issues, pull requests or discussions.**

Report them privately through GitHub: open the repository's **Security** tab and choose **Report a vulnerability** ([direct link](https://github.com/samlin0925/soniclibre/security/advisories/new)). Only the maintainer can see the report.

Please include:

- the SonicLibre version, device model and Android version;
- what an attacker can do, and the steps or a proof of concept to reproduce it;
- whether you plan to disclose it publicly, and when.

You should get a first reply within 7 days. This is a one-person, volunteer project, so a fix may take longer; you will be kept informed. Once a fix is released, the advisory is published and you are credited unless you prefer not to be.

## Scope

SonicLibre has no internet permission, no account and no server, so most issues will concern data on the device or interaction with other apps. Examples of what is in scope:

- another app causing SonicLibre to crash, change its settings or apply effects without the user's action, beyond what is described below;
- preset files (JSON import) that crash the app or cause harm beyond a rejected import;
- the floating panel or widgets exposing controls or data they should not;
- anything that lets SonicLibre's permissions be used by another app.

Known and accepted, not a vulnerability:

- **The audio session broadcast receiver is exported.** Android's audio session protocol requires it, so any app can send a fake "session opened" broadcast. SonicLibre limits this to 8 sessions and only uses it in fallback mode.
- Behavior that needs root, ADB or physical access to an unlocked device.

## Verifying downloads

Every release lists the SHA-256 checksum of the APK and the SHA-256 fingerprint of the signing certificate. See the README for how to check them. An APK signed with a different certificate is not from this project.
