$env:GITHUB_TOKEN = $env:GITHUB_TOKEN
$env:GITHUB_WEBHOOK_SECRET = $env:GITHUB_WEBHOOK_SECRET
$env:SPRING_PROFILES_ACTIVE = "dev-h2"
java -jar ".\target\code-review-assistant-0.0.1-SNAPSHOT.jar" --spring.profiles.active=dev-h2
