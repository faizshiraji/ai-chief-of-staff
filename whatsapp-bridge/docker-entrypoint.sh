#!/bin/sh
# Clear stale Chromium singleton locks (common when switching host ↔ Docker or after crash)
SESSION_DIR="${SESSION_PATH:-./session}/session"
if [ -d "$SESSION_DIR" ]; then
  rm -f "$SESSION_DIR/SingletonLock" "$SESSION_DIR/SingletonSocket" "$SESSION_DIR/SingletonCookie" 2>/dev/null
  rm -f "$SESSION_DIR/Default/SingletonLock" "$SESSION_DIR/Default/SingletonSocket" 2>/dev/null
  echo "[Entrypoint] Cleared stale Chromium profile locks in $SESSION_DIR"
fi
exec node index.js
