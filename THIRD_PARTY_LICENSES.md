# Third-party software

Folio is built with these open-source libraries:

- AndroidX: Compose (UI, Foundation, Material 3, Material Icons), Activity, Core, Core SplashScreen, Fragment, Lifecycle, Navigation, Room, DataStore, Biometric, ExifInterface, Media3 (ExoPlayer, UI, DataSource)
- Coil and Coil Video (coil-kt)
- Kotlin and kotlinx.coroutines (JetBrains)
- Inter typeface: SIL Open Font License 1.1; license text is included at `app/src/main/res/font/OFL-1.1.txt`.

The supplied Mochy-Music reference declares GPL-3.0. Its application source and app artwork were not copied into Folio; the reference was used to guide visual styling. See `docs/REFERENCE_AND_RPC.md` for details.

The supplied Discord Partner SDK AAR is not included in the distributable project because its archive did not contain a license or redistribution terms. No Discord SDK code or binary is bundled.


## Discord Social SDK

The user-supplied `discord_partner_sdk.aar` is included under `app/libs/` for this private project integration. The supplied archive did not contain a license text. Confirm Discord's applicable SDK terms and redistribution rights before publishing or redistributing an APK/project that bundles this AAR.
