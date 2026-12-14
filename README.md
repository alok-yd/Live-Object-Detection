# Object Detection Machine - a vision guide

**A browser-first, real-time visual assistance web application for blind and low-vision users.**

Object Detection Machine - a vision guide turns a phone or computer browser into a live visual description interface. The camera stream is processed in the browser using MediaPipe Tasks Vision. Detected object labels, confidence scores, and bounding boxes are shown on screen and can be spoken aloud. An optional FastAPI service can ask Gemini to explain current detector observations in plain language.

> **Safety notice:** Object Detection Machine is an experimental visual-description aid, not a certified mobility device. It can miss or mislabel objects. It cannot determine reliable physical distances, verify the user's walking path, detect every hazard, or establish that a road crossing or route is safe. It must not replace a white cane, guide dog, mobility training, or trusted human assistance.

## Web application features

- Responsive browser interface for phones, tablets, and desktop computers.
- Live camera preview using the browser's MediaDevices API.
- On-device object detection using MediaPipe Tasks Vision and an EfficientDet Lite0 model.
- Bounding-box overlays, object labels, confidence percentages, and camera-image regions.
- Local spoken announcements using the browser's speech synthesis engine.
- Optional voice commands using the browser's SpeechRecognition implementation where supported.
- English (India) and Hindi voice/language selection.
- Adjustable display confidence threshold, camera switching, start/stop controls, and repeat description.
- Optional user-triggered Gemini scene explanation through the FastAPI backend.
- Installable web-app manifest and app-shell service worker.
- Accessible controls, keyboard focus states, live status announcements, and reduced-motion styling.

## Architecture

Camera frames are captured by the browser, passed to MediaPipe Tasks Vision, and converted into object labels, confidence scores, and bounding boxes. The browser renders those observations and uses speech synthesis for spoken output. Only after a user action, the app can send a compact text summary to FastAPI, which calls a configured Gemini model.

Camera frames are analysed in the browser and are not uploaded to the FastAPI service. The Gemini endpoint receives only a compact text representation of the detector output when the user explicitly asks for a cloud explanation. MediaPipe's JavaScript package, WebAssembly files, and model are downloaded from their configured CDNs; the first detection run therefore requires an internet connection.

## Run locally

Requirements: Python 3.12+ and a modern browser.

    python -m venv .venv
    # Windows PowerShell:
    .venv\Scripts\Activate.ps1
    # macOS / Linux:
    source .venv/bin/activate
    pip install -r backend/requirements.txt
    uvicorn backend.app.main:app --reload

Open http://localhost:8000. Localhost is treated as a secure context by modern browsers, so camera permissions can be tested locally. On a deployed site, use HTTPS and grant camera permission when prompted.

No frontend build step or Node.js installation is required: the browser interface is served directly by FastAPI.

## Deploy to Render

The repository includes a root-level Dockerfile and render.yaml Blueprint. Create a Blueprint Instance for this Git repository, or create a Docker Web Service using:

| Render setting | Value |
|---|---|
| Branch | main |
| Root Directory | Leave blank |
| Runtime | Docker |
| Dockerfile Path | ./Dockerfile |
| Docker Context | . |
| Health Check Path | /health |

The service serves both the web interface and the API from one Render web service.

Optional Gemini environment variables:

- GEMINI_API_KEY: secret Google AI API key stored only on Render.
- GEMINI_MODELS: comma-separated model IDs enabled for the Google AI project, preferred first; the backend tries them in order.
- RATE_LIMIT_PER_MINUTE: per-client request limit (default 20).
- ALLOWED_ORIGINS: optional comma-separated browser origins if the API is later hosted separately. Leave empty for same-origin deployment.

After deployment, open the Render HTTPS URL and check /health. A healthy response includes app_mode set to web and web_ready set to true. Gemini remains disabled until its environment variables are configured.

## Browser support and permissions

- Use a current version of Chrome, Edge, Safari, or Firefox with WebAssembly support.
- Camera access requires HTTPS on deployed domains; localhost is permitted for local development.
- Voice output depends on the browser/device speech synthesis voices.
- Voice input depends on browser support for SpeechRecognition (commonly available in Chromium browsers; not universal).
- Browser speech recognition may use a browser/vendor speech service. It is not sent to this application's FastAPI endpoint.
- The current service worker caches the web app shell. It does not pre-cache the MediaPipe package, WASM runtime, or model, so first-run detection needs internet access.

## Detection and safety limits

The application uses the general-purpose EfficientDet Lite0 object detector. It can identify common object classes, but it is not trained or validated as a mobility hazard detector. The app reports left/centre/right **regions of the camera image only**; they are not physical directions relative to the user's body. The model does not calculate reliable distance, detect every stair, curb, hole, moving vehicle, glass panel, or other hazard, and must never be used to decide where or when to walk or cross a road.

An empty result means only that the model did not confidently recognise an object in that frame. It does not mean the scene or route is clear.

See docs/SAFETY.md, docs/PRIVACY.md, and docs/WEB_SETUP.md.

## API

- GET /health: service and web asset status.
- POST /v1/describe: user-triggered, text-only Gemini scene explanation.
- Interactive API documentation: /docs.

## Testing

    pip install -r backend/requirements.txt
    python -m unittest discover -s backend/tests -v
    python -m compileall -q backend
    node --check web/app.js

GitHub Actions runs the backend tests, Python compilation, browser JavaScript syntax check, and static asset checks on pushes and pull requests to main.

## Legacy Android prototype

The earlier Android implementation is retained in the Git history and source tree for reference only. The active application, primary deployment, and CI pipeline are now browser-first.

## Project structure

    web/                         Browser UI, live detection, voice commands, PWA assets
    backend/app/main.py          FastAPI app, health endpoint, optional Gemini proxy
    backend/tests/               Backend API tests
    Dockerfile                   Single-service Render build
    render.yaml                  Render Blueprint
    docs/                        Setup, architecture, API, privacy and safety guidance
    app/                         Legacy Android prototype (not the active product)
