# Privacy

The MVP is local-first.

- Camera frames are processed in memory by CameraX and ML Kit.
- Frames and raw audio are not recorded or saved by the app.
- The optional backend receives only a text summary of detector labels, label confidence, and image region when the user taps **Ask cloud AI**.
- Continuous video/audio streaming to Gemini is not implemented.
- Gemini credentials exist only in the backend environment.
- Camera permission is requested when starting assistance. Microphone permission is requested only when voice input is requested.
- The app does not implement face recognition or identity inference.

For production release, add a clear consent screen, a privacy policy, retention/security review, and a user-accessible cloud-AI off switch before adding image upload or streaming.
