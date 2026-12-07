# V0 foundation (build 1)

Project Proton is an independent Android project. This repository owns its source, build workflow, versioning and device acceptance.

This record describes build 1. Build 2 introduces the [hands-free interface](hand-control.md).

The original launcher opens one empty black activity. Android's own launcher, startup and navigation UI may appear. The app needs no account, network access or runtime permissions.

| Decision | V0 baseline |
| --- | --- |
| Launcher name | CORNOL GEXOR |
| Project | Proton |
| Application ID | `com.gexor.proton` |
| Version | 0.0.1, version code 1 |
| Device baseline | Android 8.0 (API 26) or later, physical acceptance on Oppo A54 with Android 11 |
| Runtime | Kotlin, one Android framework Activity, platform theme |
| Data | No storage, telemetry, background components or providers |
| Distribution | Development APK from GitHub Actions |

The app module owns the launcher and theme. Add a module or dependency when a feature needs it. The later officer entry, salute, voice and gestures have no implementation in V0. Device acceptance closes this milestone.
