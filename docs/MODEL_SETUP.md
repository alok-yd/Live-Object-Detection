# Browser detection model

## Model and runtime

The active web app uses MediaPipe Tasks Vision for JavaScript and the EfficientDet Lite0 object detector.

- JavaScript package: @mediapipe/tasks-vision, pinned to 1.4.0 in web/app.js.
- Runtime: matching MediaPipe WebAssembly files from jsDelivr.
- Model: EfficientDet Lite0 TFLite model from Google's MediaPipe model storage.
- Running mode: VIDEO, using detectForVideo() with browser video frames.
- Delegate: the client attempts GPU and falls back to CPU if GPU initialization fails.
- Display confidence threshold: 40% by default; the user can adjust the display filter in the UI.

The library, WebAssembly runtime, and model are downloaded by the browser. The first detector initialization needs internet access. Camera frames are passed to the browser-side detector and are not uploaded to the backend.

## Returned values

The object detector returns bounding boxes and ranked categories. Object Detection Machine displays the best category label, confidence score, and its position within the camera image. The left/centre/right regions are simple horizontal image partitions, not measurements of physical direction or distance.

## Model limitations

EfficientDet Lite0 is a general object detector. It does not identify every object or mobility hazard. It can miss, misclassify, or delay detections and is not trained or evaluated as a walking-path, road-crossing, stair, curb, pothole, glass, or collision-risk detector. A confidence score is not a safety probability. Empty detections are not evidence that the scene is clear.

Before considering a replacement model, verify its licence, label map, browser compatibility, precision/recall, latency, memory use, and performance on representative camera data. Do not claim new classes or safety capabilities without testing.
