import os
from functools import lru_cache
from typing import Literal

import numpy as np
from fastapi import Depends, FastAPI, HTTPException
from pydantic import BaseModel, Field

from .features import MIN_SESSIONS
from .model import Predictor

app = FastAPI(title="CogniTrend ML", version="1.0.0")


class Session(BaseModel):
    reaction_ms: float = Field(gt=0, le=20_000)
    accuracy: float = Field(ge=0, le=1)
    completion_sec: float = Field(gt=0, le=3_600)
    rt_std: float = Field(ge=0, le=20_000)


class ScoreRequest(BaseModel):
    sessions: list[Session] = Field(min_length=MIN_SESSIONS, max_length=500)


class ScoreResponse(BaseModel):
    trend_score: float
    status: Literal["STABLE", "TREND_SHIFT"]
    sessions_used: int
    model_version: str


@lru_cache(maxsize=1)
def get_predictor() -> Predictor:
    try:
        return Predictor.load(os.getenv("ARTIFACT_DIR", "artifacts"))
    except FileNotFoundError:
        raise HTTPException(503, "Model artifacts not found. Run `python -m cognitrend_ml.train`.")


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/score", response_model=ScoreResponse)
def score(req: ScoreRequest, predictor: Predictor = Depends(get_predictor)):
    series = np.array([[s.reaction_ms, s.accuracy, s.completion_sec, s.rt_std]
                       for s in req.sessions], dtype=np.float32)
    p = predictor.score(series)
    return ScoreResponse(
        trend_score=round(p, 4),
        status="TREND_SHIFT" if p >= predictor.threshold else "STABLE",
        sessions_used=min(len(series), 20),
        model_version=predictor.version,
    )
