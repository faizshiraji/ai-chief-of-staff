#!/usr/bin/env bash
# Recover a hung Docker Desktop on macOS
set -euo pipefail

echo "==> 1. Killing stuck docker CLI processes..."
pkill -9 -f "com.docker.cli" 2>/dev/null || true
sleep 1
STUCK=$(pgrep -c "com.docker.cli" 2>/dev/null || echo 0)
echo "    Stuck CLI processes remaining: $STUCK"

echo "==> 2. Checking disk space (Docker needs ~15% free)..."
df -h /System/Volumes/Data 2>/dev/null | tail -1 | awk '{print "    Used: "$5" — Available: "$4}'

echo "==> 3. Restart Docker Desktop manually:"
echo "    • Menu bar → Docker whale → Quit Docker Desktop"
echo "    • Wait 10 seconds"
echo "    • Open Docker Desktop from Applications"
echo "    • Wait until status shows 'Engine running'"
echo ""
echo "    If Quit does not work, run:"
echo "      killall 'Docker Desktop' 2>/dev/null; killall com.docker.backend 2>/dev/null"
echo ""
echo "==> 4. After restart, verify (must return in <2s):"
echo "      docker ps"
echo ""
echo "==> 5. Optional cleanup once Docker works:"
echo "      docker system prune -f"
echo "      docker builder prune -f"
echo ""
echo "==> 6. Then start the app:"
echo "      cd $(cd "$(dirname "$0")/.." && pwd)"
echo "      ./scripts/docker-up.sh"
