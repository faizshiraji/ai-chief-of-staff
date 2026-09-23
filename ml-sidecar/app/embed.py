from __future__ import annotations

import hashlib
import os
from typing import List

import numpy as np


class Embedder:
    """Prefer multilingual-e5-base when installed; else hashing fallback for CPU/RAM-tight hosts."""

    def __init__(self, dim: int = 384):
        self.dim = dim
        self._st = None
        model_name = os.environ.get("ML_EMBED_MODEL", "intfloat/multilingual-e5-base")
        try:
            from sentence_transformers import SentenceTransformer

            self._st = SentenceTransformer(model_name)
            self.backend = "e5"
        except Exception:
            self.backend = "hashing"
            self._st = None

    def embed(self, texts: List[str]) -> list[list[float]]:
        if self._st is not None:
            # e5 models expect "query: " / "passage: " prefixes; use passage for digests
            prefixed = [f"passage: {t}" for t in texts]
            vectors = self._st.encode(prefixed, normalize_embeddings=True)
            return [v.tolist() for v in vectors]
        return [self._hash_embed(t) for t in texts]

    def _hash_embed(self, text: str) -> list[float]:
        vec = np.zeros(self.dim, dtype=np.float64)
        tokens = (text or "").lower().split()
        if not tokens:
            return vec.tolist()
        for tok in tokens:
            h = int(hashlib.md5(tok.encode("utf-8")).hexdigest(), 16)
            idx = h % self.dim
            sign = 1.0 if (h // self.dim) % 2 == 0 else -1.0
            vec[idx] += sign
        norm = np.linalg.norm(vec)
        if norm > 0:
            vec /= norm
        return vec.tolist()
