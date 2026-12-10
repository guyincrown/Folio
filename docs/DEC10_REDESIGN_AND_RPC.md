# Folio visual and Discord presence update

## Included in this update
- Reworked dark palette to a graphite/navy surface system with cobalt accent.
- Launcher adaptive icon now uses the exact `folio_original_logo.png` supplied with the project; the Android splash icon uses the same drawable through the existing splash theme.
- Grid tiles now reveal with a restrained fade/scale and animate selection scale/radius.
- Navigation already uses Compose fade/slide/scale transitions; these remain enabled through the existing animation preference.
- Discord presence now receives the selected public media filename on viewer/editor routes.
- Native Discord activity keeps one start timestamp for the active app session, instead of starting a new timer for every update.
- Vault presence remains generic and never sends private filenames.

## Discord large image
The native client requests the asset key `foliologo`. Upload the Folio logo in the Discord Developer Portal under the application's Rich Presence art assets with the exact key `foliologo`. The SDK cannot upload application art from the Android app itself. Until that portal asset exists, Discord may omit the large image.

## Validation
Source changes and archive contents were inspected. A local Gradle build could not be run because this environment cannot resolve `services.gradle.org` to download the configured Gradle 8.10.2 distribution. Run the repository's GitHub Actions workflow to perform the authoritative Android build.
