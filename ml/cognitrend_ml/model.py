import json
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import torch
from torch import nn

from .features import FEATURES, WINDOW, relative, to_window

torch.backends.mkldnn.enabled = False

class TrendLSTM(nn.Module):
    def __init__(self, n_features: int = len(FEATURES), hidden: int = 32, dropout: float = 0.1):
        super().__init__()
        self.lstm = nn.LSTM(n_features, hidden, batch_first=True)
        self.head = nn.Sequential(
            nn.Dropout(dropout), nn.Linear(hidden, 16), nn.ReLU(), nn.Linear(16, 1)
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:  # returns logits
        _, (h, _) = self.lstm(x)
        return self.head(h[-1]).squeeze(-1)


@dataclass
class Predictor:
    model: TrendLSTM
    mean: np.ndarray
    std: np.ndarray
    threshold: float
    version: str

    @classmethod
    def load(cls, artifact_dir) -> "Predictor":
        d = Path(artifact_dir)
        meta = json.loads((d / "norm.json").read_text())
        model = TrendLSTM()
        model.load_state_dict(torch.load(d / "lstm.pt", map_location="cpu", weights_only=True))
        model.eval()
        return cls(model, np.array(meta["mean"], dtype=np.float32),
                   np.array(meta["std"], dtype=np.float32), meta["threshold"], meta["version"])

    def prepare(self, window_arr: np.ndarray) -> np.ndarray:
        return ((relative(window_arr) - self.mean) / self.std).astype(np.float32)

    @torch.no_grad()
    def score(self, series) -> float:
        x = torch.from_numpy(self.prepare(to_window(series, WINDOW))).unsqueeze(0)
        return float(torch.sigmoid(self.model(x)).item())
