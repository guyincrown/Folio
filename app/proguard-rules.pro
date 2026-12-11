# Folio R8 rules. Room, Coil, Media3 and AndroidX ship their own consumer rules.
# Keep line numbers so crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Discord Social SDK: its native library calls back into these Java classes through JNI (RPC binding to the
# Discord app, engine activity, auth). If R8 renames or strips them, Rich Presence silently never reaches Discord
# in release builds. The AAR's consumer rules already keep com.discord.**; this is stated here explicitly as well.
-keep class com.discord.socialsdk.** { *; }
-keep interface com.discord.socialsdk.** { *; }
-dontwarn com.discord.socialsdk.**
# Folio's JNI bridge (names must match discord_presence.cpp).
-keep class com.folio.gallery.DiscordPresenceNative { *; }
