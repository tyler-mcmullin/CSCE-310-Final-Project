#!/usr/bin/env bash
# Stops the three services. The databases keep running (use "docker compose down" to stop them).
cd "$(dirname "$0")/.."

env_value() { [ -f .env ] && grep -E "^$1=" .env | head -n1 | cut -d= -f2- || true; }
for entry in "User:USER_SERVICE_PORT:8081" "Book:BOOK_SERVICE_PORT:5001" "Order:ORDER_SERVICE_PORT:5002"; do
  IFS=: read -r name key default <<< "$entry"
  port="$(env_value "$key")"; port="${port:-$default}"
  pids="$(lsof -ti "tcp:$port" -sTCP:LISTEN 2>/dev/null || true)"
  if [ -n "$pids" ]; then
    kill $pids && echo "Stopped $name service (port $port)"
  else
    echo "$name service was not running"
  fi
done
