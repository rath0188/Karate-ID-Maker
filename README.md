# KBKA ID Maker v1.1 — Logo Focus edition
Native offline Android app for Kantho Budokan Karate Association lifetime membership cards. Uses the supplied PDF's embedded 2022 × 1275 artwork for both sides. Only the original name, number and date placeholder text has been removed from the front; the existing photo placeholder is covered by an uploaded photograph. Version 1.1 uses the exact embedded back artwork from KBKA_Logo_Focus_Print (1).pdf, including the larger KBI logo, updated affiliation layout and gold signature. The front artwork is pixel-identical to the previous PDF, so the existing front template and editable-field alignment are retained. Dynamic text uses Android sans-serif, with automatic fitting for long values.

## Build APK on GitHub (no Android Studio required)
1. Extract the ZIP. Open the extracted directory containing `settings.gradle`, `app`, and `.github`.
2. Create a **private** GitHub repository (the files include the association artwork and signature).
3. Upload all files and folders at repository root, including hidden `.github/workflows/build.yml`. If GitHub's browser uploader omits `.github`, create `.github/workflows/build.yml` manually and paste its exact contents. Commit to `main` or `master`.
4. Open Actions > Build KBKA Android APK. It starts on push to main/master or choose Run workflow.
5. When green, open the workflow run and download the artifact `KBKA-ID-Maker-APK`. Extract the artifact ZIP and install `app-debug.apk` on Android. This is a debug APK; keep the repository/build access restricted and do not distribute it publicly. For updates across independent GitHub runners, a persistent signing key is needed; otherwise uninstall/reinstall (export a backup first).

## Use
Enter full name, membership number and issue date. Choose a photograph and adjust the zoom/horizontal/vertical crop. Save Member to retain the record. Saved Members lets you search, edit and delete. Export a two-page PDF, share a PDF or save either side as PNG. Card pages are 85.60 × 53.98 mm. Print at actual size/100%, not Fit to page. Metallic-looking artwork is baked into the template; actual foil printing requires a printer that supports it. PNG images are 2022 × 1275 pixels (~600 ppi at card size). Backup and restore from the Saved Members screen; restore replaces all current records after confirmation. Backups are not encrypted and contain photos. No Internet permission or cloud storage in the app. Use a device screen lock and keep backups secure. Only authorized issuers should use the embedded signature.

## Test status
The standalone Java PDF exporter was compiled and executed against the v1.1 artwork. Both output pages were verified at 85.60 × 53.98 mm with lossless RGB payloads. Java source syntax was parsed using javac. Android SDK/Gradle are unavailable in the creation environment, so the complete APK and runtime UI still need verification via GitHub Actions and an Android device. A separately supplied sample PDF is a desktop-rendered preview of the app's layout and uses a close but not identical font to Android. 

## Updating from v1.0
The application ID and backup format are unchanged. Export a member backup first. Replace the source files in your existing private repository and run the same Actions workflow. Independent debug builds can have different signing keys; if Android refuses the update, uninstall only after confirming that your backup is safely exported, install the new APK, and restore the backup.
