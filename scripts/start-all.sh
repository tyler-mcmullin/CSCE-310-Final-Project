#!/usr/bin/env bash
# Starts the databases and all three services in the background.
# Logs go to logs/<service>.log. Stop everything with scripts/stop-all.sh.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ ! -f .env ]; then
  echo "Missing .env. Copy .env.example to .env first." >&2
  exit 1
fi

env_value() { grep -E "^$1=" .env | head -n1 | cut -d= -f2- || true; }
USER_PORT="$(env_value USER_SERVICE_PORT)"; USER_PORT="${USER_PORT:-8081}"
BOOK_PORT="$(env_value BOOK_SERVICE_PORT)"; BOOK_PORT="${BOOK_PORT:-5001}"
ORDER_PORT="$(env_value ORDER_SERVICE_PORT)"; ORDER_PORT="${ORDER_PORT:-5002}"

mkdir -p logs

port_open() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }

wait_for_port() { # name port
  for _ in $(seq 1 60); do
    if port_open "$2"; then echo "  $1 is up on port $2"; return 0; fi
    sleep 1
  done
  echo "  $1 did not start. See logs/$3.log" >&2
  exit 1
}

for p in "$USER_PORT" "$BOOK_PORT" "$ORDER_PORT"; do
  if port_open "$p"; then
    echo "Port $p is already in use. Run scripts/stop-all.sh first." >&2
    exit 1
  fi
done

echo "Starting databases..."
docker compose up -d --wait

echo "Starting user service..."
(cd user-service; nohup mvn -q compile exec:java > "$ROOT/logs/user-service.log" 2>&1 < /dev/null &)
wait_for_port "User service" "$USER_PORT" user-service

for svc in book-service order-service; do
  if [ ! -x "$svc/.venv/bin/python" ]; then
    echo "$svc/.venv is missing. See the README for the one-time setup." >&2
    exit 1
  fi
done

echo "Starting book service..."
(cd book-service; nohup .venv/bin/python app.py > "$ROOT/logs/book-service.log" 2>&1 < /dev/null &)
wait_for_port "Book service" "$BOOK_PORT" book-service

echo "Starting order service..."
(cd order-service; nohup .venv/bin/python app.py > "$ROOT/logs/order-service.log" 2>&1 < /dev/null &)
wait_for_port "Order service" "$ORDER_PORT" order-service

echo "All services are running. Start an app from clients/ (see the README)."
