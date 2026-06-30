@echo off
set GITHUB_TOKEN=%GITHUB_TOKEN%
set GITHUB_WEBHOOK_SECRET=%GITHUB_WEBHOOK_SECRET%
set OLLAMA_MODEL=deepseek-coder:1.3b
start "CodeReview-Backend" /B javaw -jar target\code-review-assistant-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev-h2 > backend.log 2>&1
echo Backend started. See backend.log for output
