# VisionGuide AI

**Real-time visual assistance for blind and low-vision users — Android MVP**

VisionGuide AI uses a phone camera, on-device object detection, and spoken guidance to describe selected observations in the camera image. The project is local-first: the camera and detector run on the Android device, and optional cloud scene explanation is a separate, user-triggered text request.

> **Safety notice:** This is an experimental visual-description aid, not a certified mobility device. It can miss or mislabel objects. It cannot verify a safe walking path, road crossing, physical distance, or obstacle-free area. It does not replace a white cane, guide dog, mobility training, or assistance from trusted people.

## What is implemented

- Native Android application using Kotlin and Jetpack Compose.
- CameraX rear-camera preview and live image analysis.
- ML Kit Object Detection in streaming mode with classification enabled.
- Real detector bounding boxes and available SDK labels over the preview.
- Left / centre / right camera-image region descriptions.
- Tracking-aware detector stream and a spoken-alert cooldown to reduce repetition.
- Android TextToSpeech for local spoken guidance.
- Basic voice command parsing for scene description, left/right/centre, door search, repeat, stop, help, and English/Hindi language switching.
- Optional FastAPI endpoint for user-triggered, text-only Gemini scene explanation.
- Backend model fallback using a configured ordered list of Gemini model IDs.
- Unit tests for zone classification, command parsing, alert cooldown, and safe empty-scene wording.
- GitHub Actions workflow for Android unit tests and a debug build.

## Important detection-model limitation

The initial implementation uses Google's ML Kit base object detector, not a custom YOLO/COCO model. The live streaming configuration is designed to detect and track the most prominent object; its optional classifier returns only five broad categories (fashion goods, food, home goods, places, and plants). It does **not** promise to recognize specific classes such as people, chairs, cars, doors, stairs, curbs, or potholes. When the SDK does not provide a label, the UI displays the generic label **Object**. See [MODEL_SETUP](docs/MODEL_SETUP.md).

## Architecture

```mermaid
flowchart TD
    A[CameraX preview and ImageAnalysis] --> B[ML Kit local object detector]
    B --> C[Bounding boxes, coarse labels and track IDs]
    C --> D[Scene and camera-image region summary]
    D --> E[Local alert cooldown]
    E --> F[Android TextToSpeech]
    G[Android SpeechRecognizer] --> H[Voice command parser]
    H --> D
    D -->|User-triggered text only| I[FastAPI backend]
    I --> J[Configured Gemini model fallback]
    J --> K[Spoken scene explanation]
```

## Repository layout

```text
app/                         Android application
  src/main/java/             Camera, detector, domain, voice, UI, assistant client
  src/test/                  Domain unit tests
backend/                     Optional FastAPI Gemini proxy
docs/                        Setup, architecture, model, privacy, safety, API, testing
.github/workflows/           Android CI
render.yaml                  Render Docker service blueprint
```

## Quick start

1. Open the repository root in Android Studio with JDK 17 and Android SDK Platform 36 installed.
2. Let Gradle sync and build the `app` run configuration.
3. Install on a physical Android device (API 23+); a rear camera is recommended.
4. Grant camera permission to start visual assistance. Microphone permission is requested only when you tap **Ask by voice**.

Terminal build (with Gradle 8.13 installed):

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The debug APK output is `app/build/outputs/apk/debug/app-debug.apk`.

See [docs/SETUP.md](docs/SETUP.md) for full setup and optional backend deployment.

## Optional Gemini backend

The cloud assistant is optional and does not receive camera frames or microphone audio. When the user taps **Ask cloud AI**, Android sends a short text summary of the latest detector labels, confidence values, and camera-image regions.

Deploy the included FastAPI service and configure these environment variables on the server:

- `GEMINI_API_KEY`: secret Google AI API key.
- `GEMINI_MODELS`: comma-separated model IDs available to the project, preferred first.
- `RATE_LIMIT_PER_MINUTE`: API request limit.
- `ALLOWED_ORIGINS`: optional browser origins; native Android requests do not use browser CORS.

Configure the app's public backend URL through a Gradle property named `assistantBaseUrl`. Never put the Gemini key in the Android application. See [docs/API.md](docs/API.md).

**Gemini Live is not implemented in this MVP.** The included backend is a request/response text explanation service. Full-duplex streaming voice, image upload, OCR, depth, and a custom fine-grained detector are future work.

## Privacy defaults

- No camera frame or raw audio recording is saved.
- Camera images are processed in memory on-device.
- No continuous video/audio upload is implemented.
- Cloud AI is an explicit button action and receives text context only.
- Gemini credentials are stored on the backend, not in the Android app.
- Camera and microphone permissions are requested only when the corresponding feature is used.

See [docs/PRIVACY.md](docs/PRIVACY.md) and [docs/SAFETY.md](docs/SAFETY.md).

## Testing status

Automated unit tests and a GitHub Actions build workflow are included. A real Android build, emulator run, physical-device validation, detection precision/recall study, thermal/battery profiling, and supervised accessibility evaluation must be performed before any field use. Passing tests alone does not establish safety.

## Roadmap

1. Run CI and fix any SDK/toolchain issues found.
2. Add reproducible physical-device latency and thermal profiling.
3. Evaluate a fine-grained, licensed object detector with a documented label set.
4. Add opt-in OCR and verified text reading.
5. Add a secure Gemini Live session design using short-lived credentials.
6. Expand accessibility review with blind and low-vision participants under supervised research conditions.
