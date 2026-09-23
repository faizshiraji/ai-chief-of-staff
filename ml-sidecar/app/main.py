from __future__ import annotations

import os
from typing import Any

from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

from app.classify import ClassifierBundle, load_active_or_latest
from app.embed import Embedder

app = FastAPI(title="ai-cos-ml-sidecar", version="0.1.0")

MODEL_DIR = os.environ.get("ML_MODEL_DIR", "/app/models")
TRAIN_TOKEN = os.environ.get("ML_TRAIN_TOKEN", "")

_bundle: ClassifierBundle | None = None
_embedder: Embedder | None = None


def get_bundle() -> ClassifierBundle | None:
    global _bundle
    if _bundle is None:
        _bundle = load_active_or_latest(MODEL_DIR)
    return _bundle


def get_embedder() -> Embedder:
    global _embedder
    if _embedder is None:
        _embedder = Embedder()
    return _embedder


class ClassifyIn(BaseModel):
    text: str = ""
    sender_priority: int = 3
    channel: str = "email"
    hour: int = 12
    word_count: int = 0
    has_media: bool = False


class ClassifyOut(BaseModel):
    urgency: str
    action: str
    confidence: float
    model_version: str


class EmbedIn(BaseModel):
    texts: list[str] = Field(default_factory=list)


@app.get("/health")
def health() -> dict[str, Any]:
    bundle = get_bundle()
    return {
        "status": "ok",
        "classifier_loaded": bundle is not None,
        "model_version": bundle.version if bundle else None,
        "embed_loaded": _embedder is not None,
    }


@app.post("/classify", response_model=ClassifyOut)
def classify(body: ClassifyIn) -> ClassifyOut:
    bundle = get_bundle()
    if bundle is None:
        raise HTTPException(status_code=503, detail="No classifier model loaded")
    urgency, action, conf = bundle.predict(
        text=body.text,
        sender_priority=body.sender_priority,
        channel=body.channel,
        hour=body.hour,
        word_count=body.word_count,
        has_media=body.has_media,
    )
    return ClassifyOut(
        urgency=urgency,
        action=action,
        confidence=float(conf),
        model_version=bundle.version,
    )


@app.post("/embed")
def embed(body: EmbedIn) -> dict[str, Any]:
    if not body.texts:
        return {"vectors": []}
    vectors = get_embedder().embed(body.texts)
    return {"vectors": vectors}


@app.post("/train")
def train(x_admin_token: str | None = Header(default=None)) -> dict[str, Any]:
    if TRAIN_TOKEN and x_admin_token != TRAIN_TOKEN:
        raise HTTPException(status_code=401, detail="Unauthorized")
    # Lazy import to keep classify path light
    from train import run_train

    result = run_train(model_dir=MODEL_DIR)
    global _bundle
    _bundle = load_active_or_latest(MODEL_DIR)
    return result
