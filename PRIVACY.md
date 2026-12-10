# Folio Privacy Policy (draft)

Last updated: December 2026. Developer: IsDivReal.

This draft describes what Folio 1.0.0 actually does. Have it reviewed before publishing in any store.

**Data leaves your phone: never.** Folio does not declare the INTERNET permission, so it has no network access.
The Discord link opens in your browser only when you tap it.

**What Folio reads.** Photos and videos on your device, via Android MediaStore, only after you grant permission.
On Android 14+ you can grant access to selected items only.

**What Folio stores (on-device, excluded from Android backup).** Settings; favorites and collections (media IDs and
names you typed); up to 10 recent searches; the private album index and encrypted files.

**Private album.** Contents are encrypted with AES-256-GCM using a per-file key. Per-file keys are wrapped by a
non-exportable AES key in the Android Keystore. File names are encrypted. Mime type, dimensions, duration and size
are stored unencrypted in Folio's private database. Access requires biometrics or your device PIN/pattern/password.
Uninstalling Folio or clearing its data permanently destroys the private album.

**Analytics, ads, accounts, trackers:** none.

**Deleting.** Folio never deletes automatically. Android confirms every deletion. Android 11+ keeps deleted items about
30 days in the system recycle bin.

Contact: via the Discord community linked in the app.
