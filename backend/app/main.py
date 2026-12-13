from __future__ import annotations

import os
import threading
import time
from collections import defaultdict, deque
from typing import Deque

import httpx
from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

APP_VERSION = "0.1.0"
API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
MODEL_NAMES = [name.strip() for name in os.getenv("GEMINI_MODELS", "").split(",") if name.strip()]
RATE_LIMIT = max(1, int(os.getenv("RATE_LIMIT_PER_MINUTE", "20")))
ALLOWED_ORIGINS = [value.strip() for value in os.getenv("ALLOWED_ORIGINS", "").split(",") if value.strip()]

app = FastAPI(title="VisionGuide AI Assistant API", version=APP_VERSION)
app.add_middleware(
    CORSMiddleware,
    allow_origins=ALLOWED_ORIGINS,
    allow_credentials=False,
    allow_methods=["GET", "POST"],
    allow_headers=["Content-Type"],
)

_request_times: dict[str, Deque[float]] = defaultdict(deque)
_rate_lock = threading.Lock()


class DescribeRequest(BaseModel):
    scene_context: str = Field(min_length=1, max_length=6000)


class DescribeResponse(BaseModel):
    text: str
    model: str


def enforce_rate_limit(client_key: str) -> None:
    now = time.monotonic()
    with _rate_lock:
        events = _request_times[client_key]
        while events and now - events[0] >= 60:
            events.popleft()
        if len(events) >= RATE_LIMIT:
            raise HTTPException(status_code=429, detail="Rate limit reached. Try again shortly.")
        events.append(now)


@app.get("/health")
async def health() -> dict[str, object]:
    return {
        "status": "ok",
        "version": APP_VERSION,
        "assistant_configured": bool(API_KEY and MODEL_NAMES),
        "configured_models": MODEL_NAMES,
        "local_detection_runs_on_device": True,
    }


@app.post("/v1/describe", response_model=DescribeResponse)
async def describe_scene(payload: DescribeRequest, request: Request) -> DescribeResponse:
    client_key = request.client.host if request.client else "unknown"
    enforce_rate_limit(client_key)

    if not API_KEY:
        raise HTTPException(status_code=503, detail="Cloud AI is not configured. Local assistance remains available.")
    if not MODEL_NAMES:
        raise HTTPException(status_code=503, detail="No Gemini models configured. Set GEMINI_MODELS on the backend.")

    system_instruction = (
        "You are VisionGuide Assistant, a calm and concise visual-description assistant. "
        "Only describe observations explicitly present in the supplied on-device detector context. "
        "Do not invent objects, distances, motion, hazards, identity, or scene details. "
        "Never say a path is clear or safe, and never instruct the user to cross, turn, or walk. "
        "Explain that left/centre/right refer to the camera image when relevant. "
        "This app supplements established mobility aids and does not replace them."
    )
    prompt = (
        "Give a short, useful spoken description of these current on-device observations. "
        "State uncertainty plainly and avoid repeating technical confidence details unless useful.\n\n"
        f"{payload.scene_context}"
    )

    failures: list[str] = []
    async with httpx.AsyncClient(timeout=httpx.Timeout(18.0, connect=5.0)) as client:
        for model_name in MODEL_NAMES:
            endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model_name}:generateContent"
            body = {
                "systemInstruction": {"parts": [{"text": system_instruction}]},
                "contents": [{"role": "user", "parts": [{"text": prompt}]}],
                "generationConfig": {"temperature": 0.2, "maxOutputTokens": 180},
            }
            try:
                response = await client.post(
                    endpoint,
                    headers={"x-goog-api-key": API_KEY, "Content-Type": "application/json"},
                    json=body,
                )
                if response.is_success:
                    data = response.json()
                    parts = data.get("candidates", [{}])[0].get("content", {}).get("parts", [])
                    text = " ".join(part.get("text", "") for part in parts).strip()
                    if text:
                        return DescribeResponse(text=text, model=model_name)
                    failures.append(f"{model_name}: empty response")
                else:
                    failures.append(f"{model_name}: HTTP {response.status_code}")
                    if response.status_code in (401, 403):
                        break
            except httpx.HTTPError as error:
                failures.append(f"{model_name}: {type(error).__name__}")

    raise HTTPException(
        status_code=502,
        detail="Gemini is temporarily unavailable for the configured models. " + "; ".join(failures[:3]),
    )
