"""Synthetic cognitive-game session generator.

Models patterns reported in the cognitive-ageing literature (slower and more
variable reaction times, more errors, slower completion) buried in realistic
noise: a practice effect, day-to-day 'mood' that is correlated across signals,
and per-user baselines. Mild decliners deliberately overlap with noisy stable
users, so the task is not trivially separable.
"""
import numpy as np

from .features import WINDOW, to_window


def simulate_user(rng: np.random.Generator, n: int, declining: bool) -> np.ndarray:
    base_rt = float(np.clip(rng.normal(900, 150), 500, 1500))
    base_acc = rng.uniform(0.70, 0.95)
    base_comp = float(np.clip(rng.normal(90, 20), 40, 180))
    base_sd = base_rt * rng.uniform(0.15, 0.30)

    i = np.arange(n)
    practice = 1 - 0.08 * (1 - np.exp(-i / 8))  # people get a bit faster early on

    mood_sigma = rng.uniform(0.02, 0.08)  # some users are just very inconsistent
    mood = np.zeros(n)
    for k in range(1, n):
        mood[k] = 0.6 * mood[k - 1] + rng.normal(0, mood_sigma)

    rt = base_rt * practice * (1 + mood) * rng.lognormal(0, 0.05, n)
    comp = base_comp * practice * (1 + 0.7 * mood) * rng.lognormal(0, 0.05, n)
    sd = base_sd * (1 + 0.5 * mood) * rng.lognormal(0, 0.08, n)
    acc = base_acc - 0.3 * mood + rng.normal(0, 0.03, n)

    if declining:
        d = rng.uniform(0.004, 0.014)                    # fractional drift per session
        onset = int(rng.integers(0, max(1, n // 3)))
        drift = d * np.clip(i - onset, 0, None)
        rt *= 1 + drift
        comp *= 1 + 0.8 * drift
        sd *= 1 + 1.5 * drift
        acc -= 0.5 * drift

    acc = np.clip(acc, 0.0, 1.0)
    return np.column_stack([rt, acc, comp, sd]).astype(np.float32)


def make_dataset(n_users: int, seed: int = 7, decline_fraction: float = 0.5):
    """Returns raw windows X of shape (N, WINDOW, 4) and labels y (1 = trend shift)."""
    rng = np.random.default_rng(seed)
    X, y = [], []
    for _ in range(n_users):
        declining = rng.random() < decline_fraction
        n = int(rng.integers(6, 41))  # histories from 6 to 40 sessions
        X.append(to_window(simulate_user(rng, n, declining), WINDOW))
        y.append(int(declining))
    return np.stack(X), np.array(y, dtype=np.float32)
