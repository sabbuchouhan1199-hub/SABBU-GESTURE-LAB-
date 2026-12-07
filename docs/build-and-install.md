# Build and update Proton

## On the phone

Builds 1 and 2 used temporary debug keys. Migration to the first permanently signed release requires one fresh install. Download **CORNOL-GEXOR.apk** from [the latest release](https://github.com/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-/releases/latest). Subsequent builds keep the package and certificate.

Opening Proton checks for updates. While the app is visible it checks every 15 minutes. **Updates** checks immediately. A newer build shows the release note and speaks it once if a compatible installed local Hindi or English TTS voice is available. Choose **Update** to download. On first use, Android may ask to allow installation from Proton, then shows its installation confirmation. **Later** returns to hand control. Hand tracking remains local and works offline.

## Publishing

The fast job builds one unsigned release candidate, runs JVM tests, verifies the embedded hand model and checks APK permissions. A temporary-key signing smoke test covers clean-runner certificate reproducibility. Pull requests only run checks. On main, a separate job receives the repository secret, signs the very same APK, verifies it and publishes an immutable versioned GitHub Release with an APK and JSON manifest. Updating docs alone skips Android CI. Manual **full** adds lint.

The Android version code is the Android workflow run number minus one. Preserve this workflow's counter when migrating CI, or assign an offset above the latest published version. Re-running a job reuses the same release number. Publication compares the preceding release certificate fingerprint and rejects a key change. The updater verifies SHA-256, byte length, package, version and installed signer before handing the file to Android.

Edit `update-notes.json` with short English and Hindi descriptions alongside a user-visible change. Otherwise the latest commit subject becomes the update note. A draft or failed run does not replace the public feed.

## One-time signer setup

Keep the RSA private key in the repository's Actions secret **PROTON_SIGNING_KEY** and in a private owner-controlled backup. The supported format is an unencrypted PKCS#8 PEM with at least 3072 bits. Set it once. The CI smoke-test key is disposable. Never install a candidate from the internal workflow artifact.

From a trusted terminal signed into GitHub as the owner, run `bash scripts/setup-signing.sh ~/proton-signing.pem` and secure the backup. For phone-only setup, use the offline signing setup page described in the README. Re-run the failed publish job after adding the secret. If the candidate has expired, run a new Android workflow on main.

## Local build

Use JDK 17, Gradle 8.9, SDK platform 35 and Build Tools 35.0.0. Run `bash scripts/prepare-hand-model.sh`, then `gradle :app:assembleRelease :app:testReleaseUnitTest`. A developer can use `:app:assembleDebug` for local test installs.

## Foundation build 1 device acceptance record

| Check | Result |
| --- | --- |
| Installs on Oppo A54 (Android 11) | Passed on 2026-12-07. Hasan confirmed installation of V0 from [Android run #1](https://github.com/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-/actions/runs/47797628961). |
| Opens to an empty black screen without a permission prompt | Awaiting device test |
| Rotate, press Home, reopen, then press Back without a crash | Awaiting device test |

Record the tested workflow run and Android version when marking these checks passed.
