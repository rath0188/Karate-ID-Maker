# KBKA ID Maker v1.3 — Instructor & Examiner Edition

Native offline Android ID card maker for Kantho Budokan Karate Association. The v1.2 home screen and Lifetime Membership artwork remain unchanged.

## Card categories
- **Instructors / Examiners → Instructor:** select Grade A, B or C, enter full name and issue date, choose and adjust a photo. Both front and back use the selected grade. Validity is fixed at 2 YEARS, as shown on the supplied PDF. The blue design is retained for all three grades. Grade A artwork comes from the original supplied PDF; B and C use localized replacement of only the grade letter on both sides, using a close matching font.
- **Instructors / Examiners → Examiner:** enter full name, issue date and photo. Purple artwork from the supplied PDF, 2 YEARS validity, no membership number or grade.
- **Lifetime Membership:** existing v1.2 red/gold design and functionality, membership number and lifetime validity unchanged.

The new front templates have only the editable name/date placeholders cleared; photographs cover the original photo placeholder. Name and date use Android sans-serif, auto-fitted for long names. Back logos, signature, certification and gold borders are preserved, except for the grade-letter replacement on B/C instructor cards. Each side is 2022 × 1275 pixels (~600 ppi) and PDF pages are 85.60 × 53.98 mm. Print at Actual size (100%). Physical foil shine requires appropriate print production.

## Save and export
All categories have photo cropping, live front/back previews, saved records, search, edit/delete, PDF/PNG export, PDF sharing, backup/restore. Instructor grade is saved with the card. Instructors, examiners and lifetime members use separate local directories and backup files. Restore the backup from the matching category; restoring replaces only that category's records. Existing Lifetime Membership backups remain compatible. Backups contain photos and are not encrypted; keep them secure. No Internet permission or cloud storage. Only authorized card issuers should use the embedded signature.

## Build APK on GitHub
1. Back up existing saved members before updating. Extract this ZIP.
2. Upload all extracted files at the root of your existing **private** repository, replacing older files. The source contains the association artwork and signature; do not expose it publicly.
3. The hidden `.github/workflows/build.yml` is included and is unchanged from v1.2. If your browser skips it, retain the existing corrected workflow in GitHub, or create the file manually using the included contents.
4. Go to Actions > Build KBKA Android APK. It runs on push to main/master or select Run workflow.
5. When green, open the run and download `KBKA-ID-Maker-APK`. Extract and install `app-debug.apk`. Application ID is unchanged; independent debug builds may use different signing keys, so Android may require uninstall/reinstall. Confirm your backup is safe before uninstalling; restore it afterwards.

## Verification
The original v1.2 Lifetime Membership artwork, home artwork, build workflow, and PDF writer are byte-for-byte unchanged. New A instructor and Examiner back images match their rendered PDF pages pixel for pixel. Grade B/C changes were checked to be confined to the letter area on both sides. All card PNGs are 2022 × 1275. Java source syntax parsed successfully with javac. Android SDK and Gradle are not available in the creation environment; full APK compilation, actual UI navigation and runtime export tests must be performed via GitHub Actions and a device.
