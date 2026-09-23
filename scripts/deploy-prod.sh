#!/usr/bin/env bash
# Deploy / update AI Chief of Staff on production VPS
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ ! -f .env ]]; then
  echo "Missing .env — copy from .env.example and configure." >&2
  exit 1
fi

docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.caddy.yml up -d

echo ""
echo "Live: https://${DOMAIN:-aichief.seltechteam.online}"
docker compose -f docker-compose.prod.yml ps
