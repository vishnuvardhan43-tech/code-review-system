#!/bin/bash
# Start AI Code Review Assistant in development mode
# Loads .env, starts Docker infra, backend, and frontend

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

# Load environment variables from .env
if [ -f .env ]; then
    echo "Loading .env..."
    set -a
    source .env
    set +a
else
    echo "ERROR: .env file not found! Copy .env.example to .env first."
    exit 1
fi

# Verify critical env vars
if [ -z "$GITHUB_WEBHOOK_SECRET" ]; then
    echo "ERROR: GITHUB_WEBHOOK_SECRET is not set in .env"
    exit 1
fi
if [ -z "$GITHUB_TOKEN" ]; then
    echo "WARNING: GITHUB_TOKEN is not set in .env"
fi

echo "=== Environment ==="
echo "WEBHOOK_SECRET: ${GITHUB_WEBHOOK_SECRET:0:3}... (len: ${#GITHUB_WEBHOOK_SECRET})"
echo "GITHUB_TOKEN:   ${GITHUB_TOKEN:0:3}... (len: ${#GITHUB_TOKEN})"
echo ""

# Start Docker infrastructure
echo "=== Starting Docker infrastructure ==="
docker compose up -d mysql qdrant ollama ollama-init
echo "Waiting for infrastructure to be healthy..."
sleep 10

# Start backend (background)
echo "=== Starting backend ==="
(cd code-review-assistant && mvn spring-boot:run -q 2>&1 | sed 's/^/[backend] /') &
BACKEND_PID=$!

# Give backend time to start
sleep 20

# Start frontend (foreground - keeps terminal open)
echo "=== Starting frontend ==="
(cd frontend && npm run dev 2>&1 | sed 's/^/[frontend] /') &
FRONTEND_PID=$!

echo ""
echo "=== All services started ==="
echo "Backend:  http://localhost:8080/api/actuator/health"
echo "Frontend: http://localhost:3000"
echo ""
echo "Press Ctrl+C to stop all services"

# Trap Ctrl+C and cleanup
trap "echo 'Shutting down...'; kill $BACKEND_PID $FRONTEND_PID 2>/dev/null; docker compose down; exit 0" INT TERM

# Wait for either process to exit
wait
