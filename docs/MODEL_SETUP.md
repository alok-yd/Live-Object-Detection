# Detection model

## Model used by the first MVP

The first MVP uses Google's ML Kit Object Detection and Tracking base model through:

```kotlin
implementation("com.google.mlkit:object-detection:17.0.2")
```

It is a real on-device detector, configured for streaming mode with coarse classification. ML Kit documents bounding boxes and tracking IDs across successive video frames. In the live streaming configuration used here, the default is to track the most prominent object in the viewfinder. The API's multiple-object mode can detect up to five objects in a frame for its static-image use case; this app does not enable that mode.

## Important label limitation

The built-in classifier labels objects only as one of five broad categories: fashion goods, food, home goods, places, and plants. It is not a comprehensive everyday-object label set. The UI therefore displays exactly the label returned by the SDK and uses the generic word **Object** when no label is available. The app must not claim that this model reliably detects a person, chair, car, door, curb, stair, or pothole.

## Future custom model replacement

For reliable fine-grained classes, evaluate a licensed mobile detector trained for the target labels (for example, a COCO-compatible model) and test its real precision/recall on representative phone-camera data. A replacement must provide:

- a documented model source, version, and license;
- verified Android runtime compatibility;
- preprocessing and output-decoding tests;
- confidence calibration and false-positive analysis;
- thermal, latency, and memory measurements on target phones.

Do not add an opaque model binary or claim specific class support without verifying the artifact and its license.
