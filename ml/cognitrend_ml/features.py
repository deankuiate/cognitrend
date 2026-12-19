"""Shared feature code. Training and serving MUST use the same functions."""
import numpy as np

FEATURES = ["reaction_ms", "accuracy", "completion_sec", "rt_std"]
WINDOW = 20        # model always sees the most recent 20 sessions
MIN_SESSIONS = 6   # below this we refuse to score (trend-only, never over-claim)


def to_window(series, window: int = WINDOW) -> np.ndarray:
    """(n, 4) raw session history -> fixed (window, 4) array.

    Keeps the most recent `window` sessions; shorter histories are left-padded by
    repeating the earliest session (i.e. 'flat before we had data').
    """
    arr = np.asarray(series, dtype=np.float32)
    if arr.ndim != 2 or arr.shape[1] != len(FEATURES):
        raise ValueError(f"expected shape (n, {len(FEATURES)}), got {arr.shape}")
    if len(arr) < MIN_SESSIONS:
        raise ValueError(f"need at least {MIN_SESSIONS} sessions, got {len(arr)}")
    arr = arr[-window:]
    if len(arr) < window:
        pad = np.repeat(arr[:1], window - len(arr), axis=0)
        arr = np.vstack([pad, arr])
    return arr


def relative(window_arr: np.ndarray) -> np.ndarray:
    """Deviation from the user's OWN window mean, so absolute skill level
    (a fast vs. slow player) doesn't matter: only change over time does."""
    mean = window_arr.mean(axis=-2, keepdims=True)
    return window_arr / np.maximum(mean, 1e-6) - 1.0


def handcrafted(rel: np.ndarray) -> np.ndarray:
    """Features for the logistic-regression baseline: slope, volatility, and
    second-half minus first-half shift for each of the 4 signals -> 12 numbers."""
    n = rel.shape[0]
    t = np.linspace(-1.0, 1.0, n)
    slopes = np.array([np.polyfit(t, rel[:, j], 1)[0] for j in range(rel.shape[1])])
    stds = rel.std(axis=0)
    half = n // 2
    shift = rel[half:].mean(axis=0) - rel[:half].mean(axis=0)
    return np.concatenate([slopes, stds, shift]).astype(np.float32)
