# Build and install V0

## Build lanes

A code push to main or a pull request targeting main assembles one debug APK, runs the small gesture-state JVM tests and checks its signature, package, launcher, permissions and embedded model. Documentation-only edits skip the build. Gradle caches dependencies and build outputs. The pinned hand model is cached separately and digest-checked on every run. APK artifact uploads use ZIP storage without recompressing the APK. Runs for the same branch or pull request supersede earlier runs.

For milestone verification, open **Actions → Android → Run workflow**, select **full** and start it on main. This also runs Android lint. The run summary records the Gradle build time. Compare cold and warm runs separately.

## Build from a checkout

Use JDK 17, Gradle 8.9, Android SDK Platform 35 and Build Tools 35.0.0. Fetch the pinned model once with `bash scripts/prepare-hand-model.sh`. From the repository root run `gradle :app:assembleDebug`. For full verification add `:app:lintDebug` to the same command. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the Oppo A54

1. Open a successful Android run while signed into GitHub. Tap the **CORNOL-GEXOR-0.0.1** artifact under **Artifacts**.
2. Extract the ZIP in Files and tap **CORNOL-GEXOR-0.0.1.apk**. If Android asks, allow the app opening the APK to install it.
3. Tap **Open**. Allow camera access while using the app and follow the [hands-free device checks](hand-control.md).

These development APKs use Android's development signing. A clean CI runner can use a different debug certificate. If Android reports a signature mismatch on a subsequent build, remove only CORNOL GEXOR before installing it. V0 stores no user data. Set up a dedicated persistent signing key before shipping updates that must install in place. Keep private signing material out of Git.

## Foundation build 1 device acceptance record

| Check | Result |
| --- | --- |
| Installs on Oppo A54 (Android 11) | Passed on 2026-12-07. Hasan confirmed installation of V0 from [Android run #1](https://github.com/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-/actions/runs/47797628961). |
| Opens to an empty black screen without a permission prompt | Awaiting device test |
| Rotate, press Home, reopen, then press Back without a crash | Awaiting device test |

Record the tested workflow run and Android version when marking these checks passed.
