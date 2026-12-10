# Discord Rich Presence integration

Folio uses the supplied Discord Social SDK AAR with its Prefab C++ library. The native bridge creates `discordpp::Client`, calls `SetApplicationId(1580431209153036321)`, and updates an unauthenticated Playing activity. It does not call `Client::Connect()` or request OAuth scopes. The presence image key is `foliologo`.

Requirements: the Discord Android app must be installed and signed in, the application ID must be registered, and `foliologo` must exist in the application's Rich Presence assets. Presence updates are optional and the gallery remains usable when Discord is unavailable. The Settings switch controls presence. Vault routes only publish generic private activity and never include filenames.

The Android AAR is included at `app/libs/discord_partner_sdk.aar`; its redistribution license was not present in the supplied archive. Confirm the SDK terms before publishing the app or redistributing the AAR.

Build: `./gradlew :app:assembleDebug`. This source integration still requires a successful Android NDK/Gradle build and on-device verification with Discord installed; do not treat compilation alone as proof that the Discord client accepted the presence.
