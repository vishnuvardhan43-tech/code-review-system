$body = @{
    model = "deepseek-coder:1.3b"
    prompt = "Say hello in JSON format"
    stream = $false
    options = @{ num_predict = 50 }
} | ConvertTo-Json

$r = Invoke-RestMethod -Uri "http://localhost:11434/api/generate" -Method POST -Body $body -ContentType "application/json" -UseBasicParsing -TimeoutSec 30
Write-Host "Response: $($r.response)"
Write-Host "Duration: $($r.total_duration/1000000000)s"
