"""Train + evaluate a logistic-regression baseline and a PyTorch LSTM on synthetic data.

    python -m cognitrend_ml.train --users 6000 --epochs 25 --out artifacts
"""
import argparse
import json
from pathlib import Path

import numpy as np
import torch
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import precision_recall_curve, precision_score, recall_score, roc_auc_score
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from torch import nn

from .features import WINDOW, handcrafted, relative
from .model import TrendLSTM
from .synth import make_dataset

VERSION = "lstm-v1"


def best_threshold(y, p) -> float:
    prec, rec, thr = precision_recall_curve(y, p)
    f1 = 2 * prec[:-1] * rec[:-1] / np.maximum(prec[:-1] + rec[:-1], 1e-9)
    return float(thr[int(np.argmax(f1))])


def report(y, p, thr) -> dict:
    pred = (p >= thr).astype(int)
    return {
        "auc": round(float(roc_auc_score(y, p)), 4),
        "recall": round(float(recall_score(y, pred)), 4),
        "precision": round(float(precision_score(y, pred)), 4),
    }


def train(users: int = 6000, epochs: int = 25, seed: int = 7, out_dir="artifacts") -> dict:
    torch.manual_seed(seed)
    np.random.seed(seed)
    out = Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)

    X_raw, y = make_dataset(users, seed=seed)
    rel = relative(X_raw)
    n = len(y)
    i_tr, i_va = int(n * 0.70), int(n * 0.85)
    split = {"train": slice(0, i_tr), "val": slice(i_tr, i_va), "test": slice(i_va, n)}

    # ---- baseline: logistic regression on hand-crafted slope/volatility/shift features
    H = np.stack([handcrafted(r) for r in rel])
    base = make_pipeline(StandardScaler(), LogisticRegression(max_iter=1000))
    base.fit(H[split["train"]], y[split["train"]])
    b_val = base.predict_proba(H[split["val"]])[:, 1]
    b_thr = best_threshold(y[split["val"]], b_val)
    b_test = base.predict_proba(H[split["test"]])[:, 1]
    baseline = report(y[split["test"]], b_test, b_thr)

    # ---- LSTM on the raw relative sequences
    mean = rel[split["train"]].reshape(-1, rel.shape[-1]).mean(axis=0)
    std = rel[split["train"]].reshape(-1, rel.shape[-1]).std(axis=0) + 1e-6
    Xn = torch.from_numpy(((rel - mean) / std).astype(np.float32))
    yt = torch.from_numpy(y)

    model = TrendLSTM()
    opt = torch.optim.Adam(model.parameters(), lr=2e-3)
    loss_fn = nn.BCEWithLogitsLoss()
    best_auc, best_state = -1.0, None
    Xtr, ytr = Xn[split["train"]], yt[split["train"]]
    for epoch in range(epochs):
        model.train()
        perm = torch.randperm(len(Xtr))
        for s in range(0, len(Xtr), 128):
            idx = perm[s:s + 128]
            opt.zero_grad()
            loss = loss_fn(model(Xtr[idx]), ytr[idx])
            loss.backward()
            opt.step()
        model.eval()
        with torch.no_grad():
            val_p = torch.sigmoid(model(Xn[split["val"]])).numpy()
        auc = roc_auc_score(y[split["val"]], val_p)
        if auc > best_auc:
            best_auc, best_state = auc, {k: v.clone() for k, v in model.state_dict().items()}

    model.load_state_dict(best_state)
    model.eval()
    with torch.no_grad():
        val_p = torch.sigmoid(model(Xn[split["val"]])).numpy()
        test_p = torch.sigmoid(model(Xn[split["test"]])).numpy()
    thr = best_threshold(y[split["val"]], val_p)
    lstm = report(y[split["test"]], test_p, thr)

    torch.save(model.state_dict(), out / "lstm.pt")
    (out / "norm.json").write_text(json.dumps({
        "mean": mean.tolist(), "std": std.tolist(), "threshold": thr,
        "window": WINDOW, "version": VERSION,
    }))
    metrics = {
        "dataset": {"users": users, "train": i_tr, "val": i_va - i_tr, "test": n - i_va,
                    "positive_rate": round(float(y.mean()), 3), "seed": seed},
        "baseline_logreg": baseline,
        "lstm": lstm,
        "auc_improvement_pct": round(100 * (lstm["auc"] - baseline["auc"]) / baseline["auc"], 2),
    }
    (out / "metrics.json").write_text(json.dumps(metrics, indent=2))
    return metrics


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--users", type=int, default=6000)
    ap.add_argument("--epochs", type=int, default=25)
    ap.add_argument("--seed", type=int, default=7)
    ap.add_argument("--out", default="artifacts")
    a = ap.parse_args()
    print(json.dumps(train(a.users, a.epochs, a.seed, a.out), indent=2))
