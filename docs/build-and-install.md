# Build and install V0

## Build lanes

A code push to main or a pull request targeting main assembles one debug APK and checks its signature, package, launcher and permissions. Documentation-only edits skip the build. Runs for the same branch or pull request supersede earlier runs.

For milestone verification, open **Actions → Android → Run workflow**, select **full** and start it on main. This also runs Android lint. The run summary records the Gradle build time. Compare cold and warm runs separately.

## Build from a checkout

Use JDK 17, Gradle 8.9, Android SDK Platform 35 and Build Tools 35.0.0. From the repository root run `gradle :app:assembleDebug`. For full verification add `:app:lintDebug` to the same command. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the Oppo A54

1. Open a successful Android run while signed into GitHub. Tap the **CORNOL-GEXOR-v0** artifact under **Artifacts**.
2. Extract the ZIP in Files and tap **CORNOL-GEXOR-v0.apk**. If Android asks, allow the app opening the APK to install it.
3. Tap **Open**. The expected app surface is solid black. Home should return to the launcher. Find **CORNOL GEXOR** to open it again.

This first APK uses Android's development signing. A clean CI runner can use a different debug certificate. If Android reports a signature mismatch on a subsequent build, remove only CORNOL GEXOR before installing it. V0 stores no user data. Set up a dedicated persistent signing key before shipping updates that must install in place. Keep private signing material out of Git.

## Device acceptance record

| Check | Result |
| --- | --- |
| Installs on Oppo A54 (Android 11) | Passed on 2026-12-07. Hasan confirmed installation of V0 from [Android run #1](https://github.com/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-/actions/runs/47797628961). |
| Both CORNOL GEXOR and GEXOR 2.0 appear in the launcher | Awaiting device confirmation |
| Opens to an empty black screen without a permission prompt | Awaiting device test |
| Rotate, press Home, reopen, then press Back without a crash | Awaiting device test |

Record the tested workflow run and Android version when marking these checks passed.
