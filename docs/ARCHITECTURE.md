# Architecture

## Active web implementation

- **Presentation**: responsive HTML, CSS, and JavaScript served by FastAPI from the web/ directory.
- **Camera**: the browser MediaDevices API requests camera permission and streams frames into an HTML video element.
- **Detection**: MediaPipe Tasks Vision runs its Object Detector in VIDEO mode in the browser. The configured EfficientDet Lite0 model returns object labels, scores, and bounding boxes.
- **Scene reasoning**: browser code converts boxes into left, centre, and right regions of the camera image. These are image regions only, not physical directions.
- **Visual output**: a canvas draws boxes over the camera preview; the scene panel lists labels, region, and confidence.
- **Voice output**: browser SpeechSynthesis speaks local observations and optional cloud explanations.
- **Voice input**: browser SpeechRecognition maps supported commands to local actions. Its audio processing is controlled by the browser and its configured provider.
- **Optional cloud assistant**: the user can explicitly send a compact text summary of current detections to FastAPI, which calls the configured Gemini model list.

## Request flow

1. The browser obtains a local camera stream after a user gesture and permission grant.
2. The browser passes video frames to MediaPipe Tasks Vision. Raw frames are not sent to FastAPI.
3. Detector results are rendered in the browser and can be spoken locally.
4. Only when the user taps the cloud explanation action, the browser sends text observations to POST /v1/describe.
5. FastAPI calls Gemini using a server-side API key and returns a short text explanation.

## Deployment

The root Dockerfile copies backend/ and web/ into one container. FastAPI serves the website, health endpoint, and Gemini proxy on the same Render Web Service. The service-worker caches local application-shell assets; the MediaPipe module, WASM files, and model remain external downloads.

## Intentional MVP boundaries

- This is a general-purpose object detector, not a mobility hazard detector.
- Physical distance, collision risk, obstacle-free paths, and safe crossings are not estimated.
- OCR, depth, route guidance, face recognition, and Gemini Live streaming are not implemented.
- Cloud AI is request/response text explanation, not a continuous audio/video assistant.
- Browser voice input is not available in every browser.
- Android Kotlin code in app/ is a legacy prototype and is not part of the active web build.
