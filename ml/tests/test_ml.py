import numpy as np
import pytest
from fastapi.testclient import TestClient

from cognitrend_ml.features import MIN_SESSIONS, WINDOW, handcrafted, relative, to_window
from cognitrend_ml.model import Predictor
from cognitrend_ml.service import app, get_predictor
from cognitrend_ml.synth import make_dataset, simulate_user
from cognitrend_ml.train import train


def test_window_pads_short_and_truncates_long():
    short = np.tile([800, 0.9, 90, 150], (7, 1))
    assert to_window(short).shape == (WINDOW, 4)
    long = np.tile([800, 0.9, 90, 150], (50, 1))
    assert to_window(long).shape == (WINDOW, 4)


def test_window_rejects_too_few_sessions():
    with pytest.raises(ValueError):
        to_window(np.ones((MIN_SESSIONS - 1, 4)))


def test_relative_is_scale_invariant():
    w = to_window(np.random.default_rng(0).uniform(1, 2, (20, 4)))
    assert np.allclose(relative(w), relative(w * 5.0), atol=1e-5)
    assert handcrafted(relative(w)).shape == (12,)


def test_synth_shapes_and_balance():
    X, y = make_dataset(400, seed=1)
    assert X.shape == (400, WINDOW, 4)
    assert 0.4 < y.mean() < 0.6
    assert (X[:, :, 1] >= 0).all() and (X[:, :, 1] <= 1).all()


def test_decliners_get_slower_on_average():
    rng = np.random.default_rng(3)
    slopes = {True: [], False: []}
    for flag in (True, False):
        for _ in range(200):
            s = simulate_user(rng, 40, flag)
            slopes[flag].append(np.polyfit(np.arange(40), s[:, 0], 1)[0])
    assert np.mean(slopes[True]) > np.mean(slopes[False]) + 1.0


@pytest.fixture(scope="module")
def artifacts(tmp_path_factory):
    d = tmp_path_factory.mktemp("artifacts")
    metrics = train(users=1500, epochs=6, seed=5, out_dir=d)
    return d, metrics


def test_models_beat_chance(artifacts):
    _, m = artifacts
    assert m["baseline_logreg"]["auc"] > 0.75
    assert m["lstm"]["auc"] > 0.75


def test_api_scores_and_validates(artifacts):
    d, _ = artifacts
    predictor = Predictor.load(d)
    app.dependency_overrides[get_predictor] = lambda: predictor
    client = TestClient(app)
    rng = np.random.default_rng(11)

    def payload(declining):
        s = simulate_user(rng, 30, declining)
        return {"sessions": [dict(zip(["reaction_ms", "accuracy", "completion_sec", "rt_std"],
                                      map(float, row))) for row in s]}

    ok = client.post("/score", json=payload(True))
    assert ok.status_code == 200
    body = ok.json()
    assert 0.0 <= body["trend_score"] <= 1.0
    assert body["status"] in {"STABLE", "TREND_SHIFT"}
    assert body["sessions_used"] == WINDOW

    too_few = {"sessions": payload(False)["sessions"][:3]}
    assert client.post("/score", json=too_few).status_code == 422
    bad = payload(False)
    bad["sessions"][0]["accuracy"] = 1.7
    assert client.post("/score", json=bad).status_code == 422
    assert client.get("/health").json() == {"status": "ok"}
    app.dependency_overrides.clear()
