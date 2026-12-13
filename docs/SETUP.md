# Setup and run

## Requirements

- Android Studio with Android SDK Platform 36 installed
- JDK 17
- A physical Android device with a rear camera is recommended
- Android 6.0 (API 23) or newer

## Open the Android app

1. Clone this repository.
2. Open the repository root in Android Studio.
3. Allow Gradle to sync.
4. Connect an Android phone and enable USB debugging.
5. Run the `app` configuration.
6. Grant camera permission when prompted. Microphone permission is requested only when you tap **Ask by voice**.

The first build downloads Gradle and Maven dependencies. The ML Kit dependency provides the on-device object-detection implementation; the app does not use hardcoded detections.

## Build from a terminal

The repository contains Gradle wrapper configuration. If the wrapper scripts are not present in your checkout, run the installed Gradle 8.13 distribution:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Optional Render backend

1. Create a Render Web Service from this repository and use the included `render.yaml`, or create a Docker service using `backend/Dockerfile` with Docker context `backend`.
2. Set `GEMINI_API_KEY` in Render's environment settings.
3. Set `GEMINI_MODELS` to a comma-separated list of model IDs currently enabled for your Google AI project, in preferred-to-fallback order.
4. Set `RATE_LIMIT_PER_MINUTE` to a suitable limit.
5. Deploy and verify `https://YOUR-SERVICE.onrender.com/health`.

Do not commit a real key. Model availability is checked by actual requests; a configured model name is not a guarantee that the account can use it.

## Point Android to the backend

For a local Gradle build, add the following to your user-level `~/.gradle/gradle.properties` or pass it as a Gradle property:

```properties
assistantBaseUrl=https://YOUR-SERVICE.onrender.com
```

Then rebuild the app. Do not put API keys in Android configuration. The backend URL is public configuration, not a secret.

## Permissions and offline behavior

- Camera permission: required only while live visual assistance is running.
- Microphone permission: requested when the user chooses voice input.
- Internet permission: used only for optional cloud scene descriptions.
- Local detection and Android TextToSpeech do not depend on Gemini. Speech recognition behavior depends on the recognizer installed on the device and may require connectivity.

## Important testing note

Use a supervised, controlled environment. Do not use the current build as a substitute for a white cane, guide dog, mobility training, or a certified navigation system.
