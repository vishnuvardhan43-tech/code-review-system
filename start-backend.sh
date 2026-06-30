#!/bin/bash
# Quick script: source .env and run backend only
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
set -a; source "$SCRIPT_DIR/.env"; set +a
echo "WEBHOOK_SECRET loaded: ${GITHUB_WEBHOOK_SECRET:0:3}... (len: ${#GITHUB_WEBHOOK_SECRET})"
cd "$SCRIPT_DIR/code-review-assistant" && mvn spring-boot:run
