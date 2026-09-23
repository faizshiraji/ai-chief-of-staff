from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import joblib
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.pipeline import FeatureUnion


URGENCY_KEYWORDS = [
    "urgent", "asap", "immediately", "deadline", "critical", "emergency",
    "জরুরি", "দ্রুত", "এখনই",
    "joruri", "druto", "ekhoni", "taratari", "please hurry",
]


def word_count(text: str) -> int:
    t = (text or "").strip()
    return 0 if not t else len(t.split())


def feature_flags(text: str) -> dict[str, float]:
    low = (text or "").lower()
    return {
        "has_question": 1.0 if "?" in (text or "") or "？" in (text or "") else 0.0,
        "urgency_kw": 1.0 if any(k in low for k in URGENCY_KEYWORDS) else 0.0,
    }


@dataclass
class ClassifierBundle:
    version: str
    urgency_model: Any
    action_model: Any
    vectorizer: Any
    meta: dict

    def _numeric(self, sender_priority: int, channel: str, hour: int, word_count_v: int, has_media: bool, text: str) -> np.ndarray:
        flags = feature_flags(text)
        ch = 1.0 if (channel or "").lower().startswith("what") else 0.0
        return np.array([[
            float(sender_priority),
            ch,
            float(hour % 24),
            float(word_count_v),
            1.0 if has_media else 0.0,
            flags["has_question"],
            flags["urgency_kw"],
        ]], dtype=np.float64)

    def predict(
        self,
        text: str,
        sender_priority: int,
        channel: str,
        hour: int,
        word_count: int,
        has_media: bool,
    ) -> tuple[str, str, float]:
        from scipy import sparse

        x_text = self.vectorizer.transform([text or ""])
        x_num = sparse.csr_matrix(self._numeric(sender_priority, channel, hour, word_count, has_media, text))
        x = sparse.hstack([x_text, x_num])

        urg_proba = self.urgency_model.predict_proba(x)[0]
        act_proba = self.action_model.predict_proba(x)[0]
        urg_idx = int(np.argmax(urg_proba))
        act_idx = int(np.argmax(act_proba))
        urgency = str(self.urgency_model.classes_[urg_idx])
        action = str(self.action_model.classes_[act_idx])
        conf = float(min(urg_proba[urg_idx], act_proba[act_idx]))
        return urgency, action, conf


def build_vectorizer() -> FeatureUnion:
    return FeatureUnion([
        ("char", TfidfVectorizer(analyzer="char_wb", ngram_range=(2, 5), min_df=2, max_features=40000)),
        ("word", TfidfVectorizer(analyzer="word", ngram_range=(1, 2), min_df=2, max_features=20000)),
    ])


def load_active_or_latest(model_dir: str) -> ClassifierBundle | None:
    root = Path(model_dir)
    if not root.exists():
        return None
    meta_files = sorted(root.glob("*/meta.json"), key=lambda p: p.stat().st_mtime, reverse=True)
    if not meta_files:
        return None
    # Prefer active=true
    chosen = None
    for mf in meta_files:
        meta = json.loads(mf.read_text())
        if meta.get("active"):
            chosen = mf
            break
    if chosen is None:
        chosen = meta_files[0]
    version_dir = chosen.parent
    meta = json.loads(chosen.read_text())
    return ClassifierBundle(
        version=meta.get("version", version_dir.name),
        urgency_model=joblib.load(version_dir / "urgency_model.joblib"),
        action_model=joblib.load(version_dir / "action_model.joblib"),
        vectorizer=joblib.load(version_dir / "vectorizer.joblib"),
        meta=meta,
    )
