# R19 handoff (not deployed)

- The SOVIA dev/prod signed manifest endpoint and existing Ed25519 public key are restored. Confirm the current publisher key matches before release. Upstream update policy remains false.
- The original Android application ID and signing configuration are unchanged; bump versionCode above the installed build before publishing. Test using an APK signed by the existing key.
- Before deployment, compare the checked-in production rules with live Firestore rules, preserve every existing match, test the new create-only rule with emulator and deploy only after review. Do not replace unrelated live rules.
- Admin views private `soviaReports` in Firebase Console using existing authorized project access. Each UID has one pending report; archive securely or delete after review to allow another. Do not expose reports publicly.
- Test: authenticated own UID create succeeds; second write, unauthenticated write, other UID, oversized message, read/list/delete all denied. Verify online submission and failure UI.
- Test OTA: no update for old code, valid signed newer manifest, bad signature, wrong package, bad SHA256, wrong APK signer, network error, existing user data preserved. Confirm actual Android compilation.
