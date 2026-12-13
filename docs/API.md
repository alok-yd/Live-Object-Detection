# Backend API

Base URL: the deployed FastAPI service.

## GET /health

Returns service version, whether a Gemini API key and model list are configured, and the configured Gemini model IDs. This is a configuration status endpoint, not a guarantee of model entitlement.

## POST /v1/describe

Request:

```json
{
  "scene_context": "Current on-device camera observations: chair (91% label confidence, left image region)."
}
```

Successful response:

```json
{
  "text": "A chair appears on the left side of your camera view.",
  "model": "configured-model-id"
}
```

The backend calls Gemini's `generateContent` REST endpoint with a constrained system instruction. Model IDs are supplied through `GEMINI_MODELS`, tried in order, and never hardcoded as assumed-available models.

The endpoint accepts text only. It does not accept camera frames, audio, or files.
