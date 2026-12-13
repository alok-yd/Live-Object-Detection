# Web application testing

## Automated checks

Run from the repository root:

    pip install -r backend/requirements.txt
    python -m unittest discover -s backend/tests -v
    python -m compileall -q backend
    node --check web/app.js

The backend tests verify that the web index and JavaScript are served, the health endpoint reports browser mode, and the describe endpoint validates its input.

GitHub Actions runs these checks for pushes and pull requests to main.

## Manual browser checks

1. Open the app on localhost or its HTTPS deployment.
2. Deny camera permission and verify a clear error is shown.
3. Grant camera permission and verify the preview appears.
4. Wait for the MediaPipe library, WASM runtime, and model to load.
5. Point the camera at common objects and verify the boxes, labels, confidence scores, and camera-image regions.
6. Adjust the confidence slider and verify low-score items are filtered from the display.
7. Test speech output, repeat, mute/unmute, and language selection.
8. Test voice recognition only in a browser that supports it; microphone permission should be requested on demand.
9. Configure Gemini and verify the cloud explanation button sends only the current text observations.
10. Inspect the browser network panel to confirm camera frames are not uploaded.
11. Check the layout at desktop and mobile viewport sizes and verify keyboard focus and screen-reader labels.
12. Test only in a controlled environment with a sighted supervisor. Do not use the app to make mobility decisions.

## Not yet validated

This repository does not represent independent testing of detector accuracy, physical-device performance, cross-browser compatibility, accessibility outcomes, or real-world mobility safety. Those require a documented test dataset, target devices, and supervised evaluations.
