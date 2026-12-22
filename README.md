# CogniTrend

![CI](https://github.com/deankuiate/cognitrend/actions/workflows/ci.yml/badge.svg)

A backend platform that ingests cognitive-game session data (reaction time, accuracy, completion time, response variability), stores it, and uses a PyTorch model to flag **trend shifts** in a user's performance over time.

Built as the backend/ML extension of [Mindful Minutes](https://github.com/deankuiate/mindfulminutes). Same design principle: **trend-only, never a diagnosis**, and **no PII** (anonymous handles, no names or emails).

```mermaid
flowchart LR
    C[Client / Mindful Minutes] -->|JWT| A[Spring Boot API<br/>Java 21]
    A -->|JPA + Flyway| D[(PostgreSQL)]
    A -->|REST, 2s timeout| M[FastAPI + PyTorch<br/>LSTM scorer]
    A -. Caffeine cache .- A
```

## Stack

| Layer | Tech |
|---|---|
| API | Java 21, Spring Boot 3.3, Spring Security (stateless JWT), Spring Data JPA, Bean Validation |
| Data | PostgreSQL 16, Flyway migrations, composite index on `(user_id, played_at DESC)` |
| ML | Python, PyTorch (LSTM), scikit-learn (baseline), FastAPI |
| Ops | Docker Compose, GitHub Actions CI, k6 load test |
| Tests | JUnit 5, Mockito, Testcontainers (real Postgres), pytest |
| Frontend | React 18, TypeScript, Vite, nginx |

## Run it

```bash
docker compose up --build          # db + ml (trains at build time) + api on :8080
python scripts/seed_demo.py --profile declining
python scripts/seed_demo.py --profile stable
```

Or by hand:

```bash
# ML service
cd ml && pip install -r requirements.txt
python -m cognitrend_ml.train --out artifacts       # ~10 s on CPU
ARTIFACT_DIR=artifacts uvicorn cognitrend_ml.service:app --port 8000

# API (needs a local Postgres, see application.yml for defaults)
cd api && mvn spring-boot:run
```

## API

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Create an anonymous account, returns JWT |
| POST | `/api/auth/login` | Returns JWT |
| POST | `/api/sessions` | Record a game session (validated) |
| GET | `/api/sessions?limit=50` | Your recent sessions |
| GET | `/api/trend` | `STABLE`, `TREND_SHIFT`, or `INSUFFICIENT_DATA` (fewer than 6 sessions) |

## The ML

Real participant data never goes in a public repo, so the model is trained on a **synthetic generator** (`ml/cognitrend_ml/synth.py`) that encodes patterns reported in the cognitive-ageing literature (slower, more variable reaction times, more errors, longer completion times) on top of realistic noise: a practice effect, day-to-day "mood" correlated across signals, and per-user baselines and volatility. Mild decliners deliberately overlap with noisy stable users.

Features are expressed **relative to each user's own window mean**, so a naturally slow player isn't flagged. Only change over time matters.

Results on a held-out test set (900 synthetic users, seed 7; reproduce with `python -m cognitrend_ml.train`):

| Model | AUC | Recall | Precision |
|---|---|---|---|
| Logistic regression (slope / volatility / half-shift features) | 0.922 | 0.824 | 0.871 |
| **LSTM (PyTorch)** | **0.942** | **0.882** | 0.861 |

The LSTM improves AUC by about 2% and recall by about 6 points over a strong hand-engineered baseline. That is a modest gain, because the baseline is already good on this synthetic task. **These numbers measure performance on synthetic data, not clinical validity.**

## Design decisions

- **Never over-claim.** Fewer than 6 sessions means no score, enforced in both the API and the ML service. Every response carries a "not a diagnosis" message.
- **Privacy by construction.** Username + password only. No names, emails or device IDs. Session rows hold only numeric game metrics.
- **Train/serve parity.** `features.py` is the single source of truth for windowing and normalisation, used by training and by the service.
- **Fail soft.** If the ML service is down, `/api/trend` returns a `503` problem response; session ingestion is unaffected because it never depends on the ML service.
- **Cache keyed on latest session id.** A new session invalidates the entry automatically, with no manual eviction.
- **Rate limiting** is an in-memory fixed window per IP, fine for one node. For multiple replicas, move it (and the cache) to Redis.

## Limitations (honest)

- Synthetic training data. Validating on real, consented, aggregate-only pilot data is the obvious next step.
- Single-node rate limiter and cache (see above).
- Not a medical device and makes no clinical claims.

## Load test

```bash
k6 run -e BASE=http://localhost:8080 loadtest/k6.js
```

Record your own numbers here after running it on your machine:

| Scenario | VUs | Throughput | p95 latency | Error rate |
|---|---|---|---|---|
| register once, then POST session + GET trend (model inference on each trend call) | 50 | ~258 req/s | 166 ms | 0.00% |
_Measured locally with k6 over 100 s: Docker Desktop on a laptop, with the database, ML service, API and load generator all on the same machine. Treat it as a relative benchmark, not a production figure._

## Dashboard

A React + TypeScript (Vite) dashboard at **http://localhost:3000** after `docker compose up --build`.

- Creates a random anonymous profile on load. No sign-up form.
- Shows the trend status and model score, charts of reaction time and accuracy, and recent sessions.
- Has buttons to simulate a stable or declining player, so you can see the model react.
- Served by nginx, which forwards `/api` to the Spring Boot service.