#Requires -Version 7.0
# my-hub 专属 Redis 实例（由 infra/redis/provision.ps1 生成，请勿直接修改实例文件）
$ErrorActionPreference = 'Stop'
$redisHome = '{{REDIS_HOME}}'
$instanceDir = '{{INSTANCE_DIR}}'
$port = {{PORT}}
$listening = Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object LocalPort -eq $port
if ($listening) {
    Write-Output "Redis (my-hub, port $port) is already listening."
    exit 0
}
Start-Process -FilePath (Join-Path $redisHome 'RedisService.exe') `
    -ArgumentList @('run', '-c', "`"$instanceDir\redis.conf`"", '--dir', "`"$instanceDir\data`"", '--port', "$port") `
    -WorkingDirectory $redisHome -WindowStyle Hidden
$ok = $false
for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Milliseconds 300
    $ok = [bool](Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object LocalPort -eq $port)
    if ($ok) { break }
}
if (-not $ok) { throw "Redis (my-hub, port $port) failed to start; see $instanceDir\logs\redis.log" }
Write-Output "Redis (my-hub, port $port) started in background."