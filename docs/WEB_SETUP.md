# Object Detection Machine - a vision guide — Web setup

## Requirements

- Python 3.12 or newer
- A current browser with camera access and WebAssembly support
- HTTPS for deployed camera access; localhost is permitted for local development

## Local development

From the repository root:

    python -m venv .venv
    # Windows PowerShell: .venv\\Scripts\\Activate.ps1
    # macOS/Linux: source .venv/bin/activate
    pip install -r backend/requirements.txt
    uvicorn backend.app.main:app --reload

Open http://localhost:8000. FastAPI serves the frontend files from web/ and the API from the same origin. There is no frontend build step.

The first detector initialization downloads the MediaPipe Tasks Vision ES module, matching WebAssembly runtime, and the EfficientDet Lite0 model from the URLs configured in web/app.js. An internet connection is needed on first use.

## Camera and microphone

1. Open the page in a modern browser.
2. Select **Start camera**.
3. Grant camera access in the browser permission prompt.
4. Use **Ask by voice** and grant microphone permission when prompted if the browser supports speech recognition.

On a deployed domain, camera and microphone APIs require a secure context (HTTPS). SpeechRecognition support varies by browser and operating system. Speech input may be processed by the browser's own recognition provider; the application does not send microphone audio to its FastAPI endpoint.

## Render deployment

Recommended: create a Blueprint Instance from the repository and let Render use render.yaml.

Manual Docker Web Service settings:

- Repository: alok-yd/Live-Object-Detection
- Branch: main
- Root Directory: leave blank
- Runtime: Docker
- Dockerfile Path: ./Dockerfile
- Docker Context: .
- Health Check Path: /health

The root Dockerfile installs the Python dependencies, copies backend/ and web/, and runs the FastAPI ASGI application. The root directory must remain the repository root because the Dockerfile copies both folders.

## Optional Gemini assistant

Set these environment variables in Render:

- GEMINI_API_KEY: your Google AI API key (secret).
- GEMINI_MODELS: comma-separated list of model IDs available to your project, preferred first.
- RATE_LIMIT_PER_MINUTE: request limit per client per minute (default 20).
- ALLOWED_ORIGINS: optional CORS origins for a separately hosted frontend. Not needed for the default same-origin deployment.

The frontend checks /health and enables the cloud-assistant button only when the backend reports that Gemini is configured. The backend sends a text-only scene summary to Gemini after a user action. It never receives raw camera frames or microphone audio.

## Verification

- GET /health should return status: ok, app_mode: web, and web_ready: true.
- Open / and confirm the Object Detection Machine interface appears.
- Start the camera and check that object labels and boxes appear.
- Test the speech toggle and browser voice input if supported.
- Configure Gemini and test **Ask AI to explain this scene**.
- Run backend tests with python -m unittest discover -s backend/tests -v.

## Offline behaviour

The service worker caches the local application shell for repeat page loads. The MediaPipe JavaScript package, WebAssembly runtime, and model are hosted externally and are not pre-cached. Detection therefore requires network access until those assets have been fetched by the browser; full offline availability is not currently promised.
