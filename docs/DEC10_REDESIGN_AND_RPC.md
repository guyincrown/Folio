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


## Source update prepared in this handoff

- Added stagger-friendly fade/scale entrance transitions and spring press feedback to album and collection cards.
- Added semantic Rich Presence updates for album search/sort, selected-media share/favorite/collection/private-album/delete actions, and appearance/grid/quality/animation/haptic/RPC settings.
- Kept the existing Inter typography and near-black Material palette; these already match Mochy's Inter-based typography and black/grey base palette.
- The supplied rainbow logo image was pixel-identical to `app/src/main/res/drawable-nodpi/folio_original_logo.png` after normalizing image dimensions. The app header, launcher foreground, and splash already reference that resource, so this update does not replace it with a duplicate.

## Discord large image note

The native SDK header confirms `ActivityAssets.SetLargeImage(...)` and `Activity.SetAssets(...)` are the supported API, and the current native implementation uses both with the configured asset key `foliologo`. The SDK source can publish that key, but whether Discord renders the image depends on the asset being present under the exact same key in the Discord application used by the installed build. This source update does not claim a live Discord-side image-render test.
