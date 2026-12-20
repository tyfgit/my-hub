#Requires -Version 7.0
# my-hub 专属 Redis 实例停止脚本（由 infra/redis/provision.ps1 生成，请勿直接修改实例文件）
$ErrorActionPreference = 'Stop'
$redisHome = '{{REDIS_HOME}}'
$port = {{PORT}}
$password = [Environment]::GetEnvironmentVariable('MY_HUB_REDIS_PASSWORD')
if ([string]::IsNullOrWhiteSpace($password)) { throw '请设置环境变量 MY_HUB_REDIS_PASSWORD' }
$previous = $env:REDISCLI_AUTH
try {
    $env:REDISCLI_AUTH = $password
    $out = & (Join-Path $redisHome 'redis-cli.exe') -h 127.0.0.1 -p $port shutdown 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0 -and $out -notmatch 'connection refused|Could not connect') { throw "shutdown failed: $($out.Trim())" }
}
finally {
    if ($null -eq $previous) { Remove-Item Env:\REDISCLI_AUTH -ErrorAction SilentlyContinue } else { $env:REDISCLI_AUTH = $previous }
}
Write-Output "Redis (my-hub, port $port) stopped."