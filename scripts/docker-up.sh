#!/usr/bin/env bash
# Start AI Chief of Staff via Docker Compose
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

die() { echo "ERROR: $*" >&2; exit 1; }

echo "==> Checking Docker daemon..."
if ! docker ps >/dev/null 2>&1; then
  die "Docker is not responding. Run: ./scripts/docker-recover.sh"
fi

echo "==> Checking .env..."
if [[ ! -f .env ]]; then
  cp .env.example .env
  die "Created .env — edit MYSQL_ROOT_PASSWORD (same as mime-go Laravel) then re-run."
fi

if grep -q 'your-mysql-root-password' .env 2>/dev/null; then
  die "Set MYSQL_ROOT_PASSWORD in .env (copy from ~/Sites/MiME_Go_v2/mime-go/.env)"
fi

echo "==> Ensuring Laravel MySQL + Redis are running..."
LARAVEL_DIR="$HOME/Sites/MiME_Go_v2/mime-go"
if [[ -d "$LARAVEL_DIR" ]]; then
  (cd "$LARAVEL_DIR" && docker compose up -d mysql redis) || \
    echo "WARN: Could not start mime-go mysql/redis — ensure they are already up."
else
  echo "WARN: mime-go not found at $LARAVEL_DIR — mysql/redis must be running on mime-go_laravel network."
fi

echo "==> Checking external network mime-go_laravel..."
if ! docker network inspect mime-go_laravel >/dev/null 2>&1; then
  die "Network mime-go_laravel missing. Start Laravel stack first: cd mime-go && docker compose up -d"
fi

echo "==> Building and starting AI Chief of Staff..."
docker compose up -d --build

echo ""
echo "==> Waiting for backend (up to 60s)..."
for i in $(seq 1 30); do
  if curl -sf -u admin:changeme http://localhost:8083/api/health >/dev/null 2>&1; then
    echo "    Backend is UP"
    break
  fi
  sleep 2
  if [[ $i -eq 30 ]]; then
    echo "    Backend not ready yet — check: docker logs ai-cos-backend"
  fi
done

echo ""
docker compose ps
echo ""
echo "============================================"
echo "  Dashboard:  http://localhost:8082"
echo "  Backend:    http://localhost:8083"
echo "  WhatsApp:   http://localhost:3001  (scan QR)"
echo "  Login:      admin / changeme"
echo "============================================"
