# Privacy defaults

Object Detection Machine is designed to keep camera processing in the browser.

- Camera frames are processed by MediaPipe in the user's browser.
- The application does not upload live camera frames or store video recordings.
- The FastAPI backend receives no camera or microphone streams.
- When the user explicitly selects **Ask AI to explain this scene**, the browser sends a compact text summary of detector labels, confidence values, and camera-image regions to POST /v1/describe.
- The Gemini API key is stored as a server-side environment variable and is never included in browser JavaScript.
- The app shell is cached by a same-origin service worker. Detector library, WASM, and model assets are fetched from their configured CDNs.
- Browser speech synthesis runs through the device/browser voice engine.
- Browser SpeechRecognition support varies. Depending on the browser and its provider, microphone audio may be processed by a browser/vendor speech service. The app does not send raw microphone audio to this FastAPI service.
- The app does not request location permission.

Users should review their browser's camera and microphone permissions and the privacy practices of any speech-recognition provider they choose to use.
