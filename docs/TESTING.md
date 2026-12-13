# Testing

## Automated

Run:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The unit tests cover image-region classification, voice-command parsing, alert cooldown, and the empty-scene safety wording.

## Manual device checks

1. Deny camera permission and verify the app remains usable with a clear status.
2. Grant camera permission and verify a live rear-camera preview appears.
3. Point the camera at common objects and verify that actual ML Kit detections, boxes, and SDK labels are shown.
4. Verify repeated stationary labels are not spoken on every frame.
5. Check Hindi/English TTS and the speech recognizer on the target device.
6. Turn off internet access and verify local detection and TTS continue.
7. Leave backend configuration empty and verify the cloud action reports unavailable without stopping the local pipeline.
8. Test in a supervised environment; do not infer mobility safety from the results.

## Not yet validated

No build or instrumentation run on a physical Android phone is represented by this repository commit. Model precision/recall, thermal behavior, battery use, and accessibility outcomes require device and dataset testing.
