# Architecture

## Current implementation

- **Camera**: CameraX `LifecycleCameraController` owns preview and live image analysis.
- **Detection**: ML Kit Object Detection runs locally in streaming mode; results include bounding boxes and tracking IDs when available.
- **Domain**: immutable detection records, image-region classification, scene summaries, voice-command parsing, and alert cooldowns are Android-independent Kotlin code.
- **Voice output**: Android TextToSpeech speaks local observations without a network dependency.
- **Voice input**: Android SpeechRecognizer maps natural phrases to a small set of local commands.
- **Optional cloud assistant**: the app sends a text-only summary of current detections to the FastAPI backend. Camera frames and microphone audio are not uploaded by this implementation.

## Data flow

```mermaid
flowchart TD
    A[CameraX preview and ImageAnalysis] --> B[ML Kit local object detector]
    B --> C[Bounding boxes, labels and track IDs]
    C --> D[Scene and camera-image region summary]
    D --> E[Local alert cooldown]
    E --> F[Android TextToSpeech]
    G[Android SpeechRecognizer] --> H[Voice command parser]
    H --> D
    D -->|User-triggered text only| I[FastAPI backend]
    I --> J[Configured Gemini model fallback]
    J --> K[Spoken scene explanation]
```

## Intentional MVP boundaries

- The ML Kit base detector gives generic object boxes, tracking IDs, and coarse labels. It is not a COCO/YOLO class detector and does not promise labels such as person, chair, car, stair, or door.
- The current app has no depth sensor integration, path planning, OCR, face recognition, or hazard classifier.
- Gemini integration is an optional request/response scene explanation, not a full-duplex Gemini Live audio session.
- If the backend is absent, the local camera, object detector, basic commands, and TTS remain usable.
