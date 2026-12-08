# Hands-free interface • 0.0.1 (build 2)

The front camera follows one index fingertip. On first launch, grant Android's camera permission. Rest the phone on a stand, hold one hand in even light and point to Aqua, Amber or Iris. Hold on the tile for 350 ms until the ring fills. The surface changes colour. Leaving and returning arms it for another selection. System permission and recovery dialogs use Android controls.

CameraX requests 640 × 480 frames, rotates them for the display and drops queued frames during analysis. MediaPipe Hand Landmarker runs on a single background worker. The pointer mirrors the selfie view, smooths small movements and responds more quickly to larger ones. Lost hands, switching tiles and long frame gaps reset selection. Camera capture ends when the app leaves the foreground. The app processes frames in memory and has no internet permission. The measured milliseconds on screen cover conversion and inference for an analyzed frame, excluding camera/display latency and intentional dwell time.

## Guided timing and selection test

In the update-enabled build, hold on **Test × 10**, then select each requested colour. The app scores the first selection per round and displays the score and median analysis time after ten prompts. The 350 ms hold is unchanged. A 480 × 360 preferred camera size reduces conversion work where supported. The live readout separates bitmap preparation from model inference. Both run locally. Internet access is used for the release feed and APK downloads.

## Device trial • Oppo A54, Android 11

On 7 December 2026, the device tester confirmed that the pointer followed their finger while using build 2 hands-free on the Oppo A54.

| Check | Acceptance target | Result |
| --- | --- | --- |
| Selection | Aim for each of the three colours 10 times in mixed order. At least 27/30 correct first attempts. | Build 6 guided test, 8 December 2026: the tester reported three runs of 10/10 (30/30 first selections). The guided score cleared the 27/30 threshold. The fixed prompt sequence does not give exactly ten trials per colour across three runs. |
| Idle and crossing | Remove hand, sweep across targets, then hold over one. Zero unwanted changes in 30 seconds. | Pending |
| Responsiveness | After warm-up, note typical and highest displayed analysis ms in normal light. Initial target ≤80 ms typical. Note visible lag separately. | Build 6: tester reported 170 ms. Per-run timing summaries were not supplied. Build 2: median displayed analysis time was 183 ms across 101 readable one-second samples, with a maximum sampled value of 449 ms. |
| Recovery | Rotate, switch away and reopen. Test permission denial, grant and offline launch. | Pending |

The 7 December screen recording shows 41 visible colour changes after the initial Aqua state, including all three targets. Intended selections were not annotated, so first-attempt accuracy and accidental selections remain unscored. The hand briefly disappeared from tracking before the 449 ms reading. These times measure frame analysis only.

Accuracy and latency targets require physical measurements. The CI unit tests exercise selection logic with synthetic timestamps.

Model: Google MediaPipe Hand Landmarker float16 bundle, version 1, packaged in the APK. The preparation script pins the source URL and SHA-256. [Model overview](https://developers.google.com/edge/mediapipe/solutions/vision/hand_landmarker).
