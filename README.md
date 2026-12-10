# Folio

A private, offline, open-source Android gallery by **IsDivReal**. Kotlin, Jetpack Compose, Material 3. Free, no ads, no accounts, no internet permission.

Discord: https://discord.gg/xKRhDPcRu

Package `com.folio.gallery` | min Android 8.0 (API 26) | target API 35

## Get the APK (no PC needed)

1. Create a GitHub repository and push this folder's contents (the project root is this folder).
2. Open the **Actions** tab. The *Build Folio APK* workflow runs on every push (or press *Run workflow*).
3. When it finishes, download **Folio-debug-apk** from the run page and install it.
4. Optional: add your own signing key to also get **Folio-release-apk**: see `docs/SIGNING.md`.

Local build: open in Android Studio (Ladybug or newer, JDK 17) and run, or use `./gradlew :app:assembleDebug` with the Android SDK installed.

## Visual design

Folio uses an Inter-based monochrome design system with a compact animated navigation dock, restrained screen transitions, rounded media thumbnails and consistent album/collection cards. See `docs/REFERENCE_AND_RPC.md` for the reference adaptation and current Discord RPC status.

## Features

Photos grid grouped by date, newest/oldest, 2-6 columns, photo/video filter, video badges with duration, multi-select with share / favorite /
collection / private / delete. Albums from real device folders (Camera, Screenshots, Downloads first) with search and sorting, plus an
"All videos" library view that is labelled as not a folder. Collections stored inside Folio (labelled as such). Full-screen viewer with
pinch, double-tap zoom, pan, swipe, details sheet and EXIF; Media3 video player with seek bar, full screen, audio focus, lifecycle pause.
Search by file name, album, type, month/year and favorites, with recent searches and suggestions from your own library. Non-destructive editor
(crop, rotate, flip, brightness, contrast, exposure, saturation, hold-to-compare, save as new copy in Pictures/Folio). Private album with
Keystore-backed chunked AES-256-GCM, biometric / device-credential unlock, FLAG_SECURE, auto-lock. Recently deleted with restore (Android 11+),
duplicate finder (size + SHA-256), storage overview, dark/light/system theme, 6 accents, haptics and animation toggles, thumbnail quality.

## Known limits (honest list)

- **Not yet compiled or run by the author of this package.** It was written in an environment without the Android SDK or network. Expect to fix a few compile errors on the first CI run (see docs/TESTING.md).
- Recently deleted needs Android 11+. On Android 8-10 deletes are permanent, always behind a confirmation.
- Private album: names are encrypted; mime type, dimensions, duration are not. No private-video thumbnails on disk; thumbnails are decoded in memory each time the album is unlocked.
- Editor exports at most about 16 megapixels; saves JPEG (PNG stays PNG); does not carry over EXIF. Video editing is not supported.
- No Android photo-picker integration (not needed: Folio reads MediaStore directly; on Android 14 use "Select more" for partial access).
- English only. Favorites/collections reference MediaStore IDs; they are not carried across a factory reset or reinstall.
- Debug-signed APKs can trigger Play Protect prompts; see docs/SIGNING.md. This is not a Play Store release.

## Docs

`PRIVACY.md`, `THIRD_PARTY_LICENSES.md`, `docs/SIGNING.md`, `docs/TESTING.md`.
