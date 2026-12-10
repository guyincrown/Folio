# Signing a release APK (one-time, free)

The workflow always builds a **debug APK** (signed with the standard Android debug key). To also get a **release APK**
signed with *your own* key, create a key once and store it as GitHub secrets. Never commit the key file.

## 1. Create the key (needs Java; on a PC or Termux)

    keytool -genkeypair -v -keystore folio-release.jks -alias folio -keyalg RSA -keysize 4096 -validity 10000

Choose a strong password. **Back this file up.** If you lose it you cannot publish updates that install over the old version.

## 2. Add repository secrets

GitHub repo > Settings > Secrets and variables > Actions > New repository secret:

| Secret | Value |
| --- | --- |
| `FOLIO_KEYSTORE_BASE64` | output of `base64 -w0 folio-release.jks` |
| `FOLIO_KEYSTORE_PASSWORD` | keystore password |
| `FOLIO_KEY_ALIAS` | `folio` |
| `FOLIO_KEY_PASSWORD` | key password (same as keystore password if you pressed Enter) |

Push again. The run now uploads `Folio-release-apk` too.

## About "Google Play Protect" warnings

Play Protect may still show "unrecognized app" for any APK installed outside the Play Store, especially from a
brand-new developer key. Folio does what is in its control to avoid being flagged: current target SDK, a signed
release build, no INTERNET permission, no dynamic code loading, no obfuscated native code. A prompt like
"Install anyway" can still appear and only goes away as the signing key builds reputation or via Play Store distribution.
