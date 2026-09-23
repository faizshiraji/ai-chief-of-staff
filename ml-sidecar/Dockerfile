FROM python:3.11-slim

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential libgomp1 curl \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app
COPY train.py .
COPY tests ./tests

RUN mkdir -p /app/models

ENV PYTHONUNBUFFERED=1
ENV ML_MODEL_DIR=/app/models
ENV ML_EMBED_MODEL=intfloat/multilingual-e5-base

EXPOSE 8091

HEALTHCHECK --interval=30s --timeout=5s --retries=5 --start-period=40s \
  CMD curl -fsS http://127.0.0.1:8091/health || exit 1

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8091"]
