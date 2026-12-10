# Mochy visual adaptation and Discord SDK status

## Visual adaptation

The Mochy-Music repository was inspected as a design reference. Its source declares GPL-3.0. Folio does not copy Mochy's Kotlin implementation, app artwork, or other application assets; the adaptation uses a similar broad visual direction while keeping Folio's own screens and behaviour.

Changes in this update:
- Kept the bundled Inter family and monochrome black/white/gray Material palette.
- Increased shared page-title hierarchy and tightened metadata spacing in the common top bar.
- Reworked the bottom navigation into a compact floating surface with a spring-animated selected pill and restrained icon scaling.
- Added restrained horizontal movement to screen transitions, respecting the existing animation preference.
- Added small rounded corners and consistent gutters to media thumbnails, with a short Coil crossfade to soften image arrival.
- Refined album and collection card spacing and corner radii.
- Added a Gradle 8.10.2 wrapper so the project can be built locally with `./gradlew`.

These are an original Folio adaptation, not a pixel-identical port of Mochy. The apps have different purposes and screen structures. No claim of an exact visual match or verified performance is made until the APK is built and tested on-device.

## Discord Social SDK

The supplied `discord_partner_sdk.aar` was inspected. It contains Java bindings (`DiscordRpcClient`, `DiscordSocialSdkInit`, `NativeCalls`), native libraries for armeabi-v7a, arm64-v8a, x86 and x86_64, and C++ headers. The Java wrapper exposes a `connect(long)` / `sendFrame(String)` / `disconnect()` transport. The C++ header documents `discordpp::Client::UpdateRichPresence`, but the AAR does not include a license file or a complete Android JNI integration sample that can be safely adapted and verified here.

The AAR is intentionally not bundled, and no RPC feature is claimed as implemented. Do not distribute the supplied AAR publicly until its applicable Discord SDK license and redistribution terms have been confirmed. A real integration still needs the supported initialization bridge, callback/lifecycle handling and documented activity payload path. The requested Discord application ID is `1580431209153036321`; the requested large image asset key is `foliologo`. The asset key must also exist in the Discord Developer Portal.

## Verification limits

This environment does not have an Android SDK or Gradle installation, so no local APK build, emulator run, gallery regression test, Discord-client test, or Redmi Note 8 Pro performance test was run. The Gradle wrapper was added, but its first build must be verified through GitHub Actions or on a machine with the Android SDK. See `docs/TESTING.md`.
