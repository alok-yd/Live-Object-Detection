# Backend API

The web application and API are served from the same FastAPI origin.

## GET /health

Returns service version, application mode, whether the web index is present, and whether the optional Gemini service is configured.

Example response:

    {
      "status": "ok",
      "version": "1.0.0",
      "app_mode": "web",
      "web_ready": true,
      "assistant_configured": false,
      "configured_model_count": 0,
      "video_processing": "browser"
    }

## POST /v1/describe

Accepts the current browser detector observations as plain text context. It does not accept images, video, audio, or files.

Request:

    {
      "scene_context": "{\"source\":\"on-device browser object detector\",\"observations\":[{\"label\":\"person\",\"confidence_percent\":91,\"camera_image_region\":\"Centre image\"}]}",
      "language": "en"
    }

The optional language field accepts en (default) or hi and controls the response language.

Successful response:

    {
      "text": "A person is visible near the centre of the camera image.",
      "model": "configured-model-id"
    }

The backend calls Gemini's generateContent REST endpoint with a constrained system instruction. Model IDs are supplied through GEMINI_MODELS, tried in order, and never hardcoded as assumed-available models. Requests are rate-limited.

## API documentation

Interactive OpenAPI documentation is available at /docs and its schema at /openapi.json.
