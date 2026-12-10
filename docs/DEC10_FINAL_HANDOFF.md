# Folio — December 10 handoff

This archive is a source-project update based on the supplied Folio project and Mochy-Music reference.

## Applied
- Reworked the dark palette toward Mochy’s monochrome black/charcoal/white base while retaining Folio accent settings and light mode.
- Kept the bundled Inter font family and its available weights (the reference uses bundled Inter with a global semi-bold baseline).
- Added the supplied rainbow Folio mark to the shared app header.
- Kept the rainbow asset wired to the adaptive launcher foreground and splash icon.
- Removed any configured splash animation hold; Android’s platform splash itself cannot be completely suppressed on modern Android.
- Refined gallery grid spacing and tile corner treatment.
- Preserved the existing navigation transitions, animated tab selection, media loading crossfade, viewer/editor screens, vault, and Discord integration.
- Kept the Discord large image asset key set to `foliologo`; presence timestamps are held natively for the client session.

## Important
This is not a line-for-line port of Mochy-Music. Mochy is a music player with a much larger bespoke component system; Folio remains a gallery app and its existing functional screens have been preserved. The changes here adapt the reference’s typography, dark palette, restrained surfaces, rounded geometry, and motion language to Folio.

No build or device test was run, per request. Treat this as a source ZIP, not a verified APK.
