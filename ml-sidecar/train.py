#!/usr/bin/env python3
"""Train urgency/action classifiers from ANALYZED MySQL rows. Time-ordered 80/20 split."""
from __future__ import annotations

import json
import os
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import joblib
import numpy as np
import pymysql
from lightgbm import LGBMClassifier
from scipy import sparse
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, confusion_matrix
from sklearn.utils.class_weight import compute_sample_weight

from app.classify import URGENCY_KEYWORDS, build_vectorizer, feature_flags


def db_connect():
    return pymysql.connect(
        host=os.environ.get("ML_DB_HOST", "mysql"),
        port=int(os.environ.get("ML_DB_PORT", "3306")),
        user=os.environ.get("ML_DB_USER", "ml_readonly"),
        password=os.environ.get("ML_DB_PASSWORD", ""),
        database=os.environ.get("ML_DB_NAME", "ai_assistant"),
        charset="utf8mb4",
        cursorclass=pymysql.cursors.DictCursor,
    )


def load_rows(conn) -> list[dict]:
    sql = """
    SELECT 'email' AS channel, body_text AS text, urgency, suggested_action AS action,
           sender_priority, hour_of_day AS hour, word_count, 0 AS has_media,
           COALESCE(analyzed_at, received_at, ingested_at) AS ts, id AS record_id
    FROM email_messages
    WHERE analysis_status = 'ANALYZED' AND urgency IS NOT NULL AND suggested_action IS NOT NULL
    UNION ALL
    SELECT 'whatsapp', body_text, urgency, suggested_action,
           sender_priority, hour_of_day, word_count, has_media,
           COALESCE(analyzed_at, received_at, ingested_at), id
    FROM whatsapp_messages
    WHERE analysis_status = 'ANALYZED' AND urgency IS NOT NULL AND suggested_action IS NOT NULL
    ORDER BY ts ASC
    """
    with conn.cursor() as cur:
        cur.execute(sql)
        rows = list(cur.fetchall())
    return rows


def load_feedback_weights(conn) -> dict[tuple[str, int], float]:
    """Human corrections get 3x sample weight. Keyed loosely by message id when present."""
    weights: dict[tuple[str, int], float] = {}
    try:
        with conn.cursor() as cur:
            cur.execute(
                """
                SELECT message_source, message_record_id, feedback_type
                FROM ai_feedback
                WHERE message_record_id IS NOT NULL
                """
            )
            for r in cur.fetchall():
                src = (r["message_source"] or "EMAIL").lower()
                channel = "whatsapp" if "what" in src else "email"
                weights[(channel, int(r["message_record_id"]))] = 3.0
    except Exception:
        pass
    return weights


def numeric_matrix(rows: list[dict]) -> np.ndarray:
    out = []
    for r in rows:
        text = r.get("text") or ""
        flags = feature_flags(text)
        ch = 1.0 if r.get("channel") == "whatsapp" else 0.0
        out.append([
            float(r.get("sender_priority") or 3),
            ch,
            float((r.get("hour") or 12) % 24),
            float(r.get("word_count") or 0),
            1.0 if r.get("has_media") else 0.0,
            flags["has_question"],
            flags["urgency_kw"],
        ])
    return np.asarray(out, dtype=np.float64)


def conf_coverage(y_true, proba, classes, thresholds=(0.70, 0.80, 0.90)):
    report = {}
    max_p = proba.max(axis=1)
    pred = classes[proba.argmax(axis=1)]
    for t in thresholds:
        mask = max_p >= t
        covered = float(mask.mean()) if len(mask) else 0.0
        acc = float((pred[mask] == y_true[mask]).mean()) if mask.any() else 0.0
        report[str(t)] = {"coverage": round(covered, 4), "accuracy": round(acc, 4)}
    return report


def pick_better(name_a, score_a, name_b, score_b):
    return (name_a, score_a) if score_a >= score_b else (name_b, score_b)


def train_task(X_train, y_train, X_test, y_test, sample_weight):
    lr = LogisticRegression(max_iter=500, class_weight="balanced", n_jobs=1)
    lr.fit(X_train, y_train, sample_weight=sample_weight)
    lgbm = LGBMClassifier(
        n_estimators=120,
        learning_rate=0.05,
        class_weight="balanced",
        verbose=-1,
    )
    lgbm.fit(X_train, y_train, sample_weight=sample_weight)

    lr_acc = float((lr.predict(X_test) == y_test).mean()) if len(y_test) else 0.0
    lg_acc = float((lgbm.predict(X_test) == y_test).mean()) if len(y_test) else 0.0
    winner_name, _ = pick_better("logreg", lr_acc, "lightgbm", lg_acc)
    model = lr if winner_name == "logreg" else lgbm
    proba = model.predict_proba(X_test) if len(y_test) else np.zeros((0, 1))
    pred = model.predict(X_test) if len(y_test) else np.array([])
    metrics = {
        "winner": winner_name,
        "logreg_acc": lr_acc,
        "lightgbm_acc": lg_acc,
        "report": classification_report(y_test, pred, output_dict=True, zero_division=0) if len(y_test) else {},
        "confusion": confusion_matrix(y_test, pred).tolist() if len(y_test) else [],
        "confidence_thresholds": conf_coverage(y_test, proba, model.classes_) if len(y_test) else {},
    }
    return model, metrics


def run_train(model_dir: str | None = None) -> dict[str, Any]:
    model_dir = model_dir or os.environ.get("ML_MODEL_DIR", "/app/models")
    conn = db_connect()
    try:
        rows = load_rows(conn)
        fb_weights = load_feedback_weights(conn)
    finally:
        conn.close()

    if len(rows) < 20:
        return {"ok": False, "error": f"Need >=20 ANALYZED rows, got {len(rows)}"}

    split = int(len(rows) * 0.8)
    train_rows, test_rows = rows[:split], rows[split:]
    texts_train = [(r.get("text") or "") for r in train_rows]
    texts_test = [(r.get("text") or "") for r in test_rows]

    vectorizer = build_vectorizer()
    X_text_train = vectorizer.fit_transform(texts_train)
    X_text_test = vectorizer.transform(texts_test)
    X_num_train = sparse.csr_matrix(numeric_matrix(train_rows))
    X_num_test = sparse.csr_matrix(numeric_matrix(test_rows))
    X_train = sparse.hstack([X_text_train, X_num_train])
    X_test = sparse.hstack([X_text_test, X_num_test])

    y_urg_train = np.array([str(r["urgency"]).upper() for r in train_rows])
    y_urg_test = np.array([str(r["urgency"]).upper() for r in test_rows])
    y_act_train = np.array([str(r["action"]).upper() for r in train_rows])
    y_act_test = np.array([str(r["action"]).upper() for r in test_rows])

    sw = np.array([
        fb_weights.get((r["channel"], int(r["record_id"])), 1.0) for r in train_rows
    ], dtype=np.float64)

    urg_model, urg_metrics = train_task(X_train, y_urg_train, X_test, y_urg_test, sw)
    act_model, act_metrics = train_task(X_train, y_act_train, X_test, y_act_test, sw)

    version = datetime.now(timezone.utc).strftime("v%Y%m%dT%H%M%SZ") + "-" + uuid.uuid4().hex[:6]
    out = Path(model_dir) / version
    out.mkdir(parents=True, exist_ok=True)
    joblib.dump(urg_model, out / "urgency_model.joblib")
    joblib.dump(act_model, out / "action_model.joblib")
    joblib.dump(vectorizer, out / "vectorizer.joblib")
    meta = {
        "version": version,
        "task": "urgency_action",
        "trained_at": datetime.now(timezone.utc).isoformat(),
        "train_rows": len(train_rows),
        "test_rows": len(test_rows),
        "active": False,
        "urgency_keywords": URGENCY_KEYWORDS,
        "metrics": {"urgency": urg_metrics, "action": act_metrics},
    }
    (out / "meta.json").write_text(json.dumps(meta, indent=2))

    # Best-effort insert into ml_models (app user may have write; readonly will skip)
    try:
        write_conn = pymysql.connect(
            host=os.environ.get("ML_DB_HOST", "mysql"),
            port=int(os.environ.get("ML_DB_PORT", "3306")),
            user=os.environ.get("ML_DB_WRITE_USER", os.environ.get("ML_DB_USER", "root")),
            password=os.environ.get("ML_DB_WRITE_PASSWORD", os.environ.get("ML_DB_PASSWORD", "")),
            database=os.environ.get("ML_DB_NAME", "ai_assistant"),
            charset="utf8mb4",
        )
        with write_conn.cursor() as cur:
            cur.execute(
                """
                INSERT INTO ml_models (version, task, trained_at, train_rows, test_rows, metrics_json, active)
                VALUES (%s, %s, UTC_TIMESTAMP(6), %s, %s, %s, 0)
                """,
                (version, "urgency_action", len(train_rows), len(test_rows), json.dumps(meta["metrics"])),
            )
        write_conn.commit()
        write_conn.close()
    except Exception as e:
        meta["db_insert_error"] = str(e)

    return {"ok": True, "version": version, "metrics": meta["metrics"], "path": str(out)}


if __name__ == "__main__":
    print(json.dumps(run_train(), indent=2))
