@echo off
set GITHUB_WEBHOOK_SECRET=%GITHUB_WEBHOOK_SECRET%
set GITHUB_TOKEN=%GITHUB_TOKEN%
set SPRING_PROFILES_ACTIVE=dev
start /MIN cmd /c "java -jar target\code-review-assistant-0.0.1-SNAPSHOT.jar --server.port=8080 > app.log 2>&1"
