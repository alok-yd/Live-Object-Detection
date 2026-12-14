from __future__ import annotations

import os
import threading
import time
from collections import defaultdict, deque
from pathlib import Path
from typing import Deque, Literal

import httpx
from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

APP_VERSION = "1.0.0"
API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
MODEL_NAMES = [name.strip() for name in os.getenv("GEMINI_MODELS", "").split(",") if name.strip()]
RATE_LIMIT = max(1, int(os.getenv("RATE_LIMIT_PER_MINUTE", "20")))
ALLOWED_ORIGINS = [value.strip() for value in os.getenv("ALLOWED_ORIGINS", "").split(",") if value.strip()]
ROOT_DIR = Path(__file__).resolve().parents[2]
WEB_DIR = ROOT_DIR / "web"

app = FastAPI(
    title="Object Detection Machine - a vision guide",
    description="Browser-first live visual assistance with optional text-only Gemini explanations.",
    version=APP_VERSION,
)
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
    language: Literal["en", "hi"] = "en"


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


@app.middleware("http")
async def add_security_headers(request: Request, call_next):
    response = await call_next(request)
    response.headers["X-Content-Type-Options"] = "nosniff"
    response.headers["Referrer-Policy"] = "strict-origin-when-cross-origin"
    response.headers["X-Frame-Options"] = "DENY"
    response.headers["Permissions-Policy"] = "camera=(self), microphone=(self), geolocation=()"
    if request.url.path in {"/", "/index.html", "/sw.js", "/manifest.webmanifest"}:
        response.headers["Cache-Control"] = "no-cache, no-store, must-revalidate"
        response.headers["Pragma"] = "no-cache"
    return response


@app.get("/health")
async def health() -> dict[str, object]:
    return {
        "status": "ok",
        "version": APP_VERSION,
        "app_mode": "web",
        "web_ready": (WEB_DIR / "index.html").is_file(),
        "assistant_configured": bool(API_KEY and MODEL_NAMES),
        "configured_model_count": len(MODEL_NAMES),
        "video_processing": "browser",
    }


@app.post("/v1/describe", response_model=DescribeResponse)
async def describe_scene(payload: DescribeRequest, request: Request) -> DescribeResponse:
    client_key = request.client.host if request.client else "unknown"
    enforce_rate_limit(client_key)

    if not API_KEY:
        raise HTTPException(status_code=503, detail="Cloud AI is not configured. Local browser assistance remains available.")
    if not MODEL_NAMES:
        raise HTTPException(status_code=503, detail="No Gemini models configured. Set GEMINI_MODELS on the backend.")

    system_instruction = (
        "You are Object Detection Machine, a calm and concise visual-description assistant. "
        "Only describe observations explicitly present in the supplied on-device detector context. "
        "Do not invent objects, distances, motion, hazards, identity, or scene details. "
        "Never say a path is clear or safe, and never instruct the user to cross, turn, or walk. "
        "Left, centre, and right refer only to regions of the camera image, not the person's body or travel direction. "
        "An empty detector result is not evidence that an area is clear. "
        "This app supplements established mobility aids and does not replace them."
    )
    output_language = "natural, concise Hindi" if payload.language == "hi" else "concise English"
    prompt = (
        f"Respond in {output_language}. Give a short, useful spoken description of these current on-device observations. "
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


# Mount the browser application last so API and health routes remain reachable.
app.mount("/", StaticFiles(directory=str(WEB_DIR), html=True), name="web")
