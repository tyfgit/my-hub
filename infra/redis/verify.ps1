#Requires -Version 7.0
<#
.SYNOPSIS
  my-hub Redis 实例隔离验收：NOAUTH 拒绝、密码 PING、只监听 127.0.0.1、读写与 TTL 正常。

.DESCRIPTION
  需要环境变量：MY_HUB_REDIS_PASSWORD（缺失直接失败）。
#>
param(
    [string]$RedisHome = 'D:\dev\redis\Redis-8.12.2-Windows-x64-msys2-with-Service',
    [int]$Port = 6380
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$redisPassword = [Environment]::GetEnvironmentVariable('MY_HUB_REDIS_PASSWORD')
if ([string]::IsNullOrWhiteSpace($redisPassword)) { throw '请设置环境变量 MY_HUB_REDIS_PASSWORD' }

$cli = Join-Path $RedisHome 'redis-cli.exe'
if (-not (Test-Path -LiteralPath $cli)) { throw "未找到 redis-cli: $cli" }

$failed = $false

function Invoke-RedisCli([string[]]$cliArgs, [string]$password) {
    $previous = $env:REDISCLI_AUTH
    try {
        if ([string]::IsNullOrEmpty($password)) { Remove-Item Env:\REDISCLI_AUTH -ErrorAction SilentlyContinue } else { $env:REDISCLI_AUTH = $password }
        $out = & $cli -h 127.0.0.1 -p $Port @cliArgs 2>&1 | Out-String
        return [pscustomobject]@{ Output = $out.Trim(); ExitCode = $LASTEXITCODE }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:\REDISCLI_AUTH -ErrorAction SilentlyContinue } else { $env:REDISCLI_AUTH = $previous }
    }
}

# 1. 无密码必须被拒绝
$r = Invoke-RedisCli @('ping') ''
if ($r.Output -match 'NOAUTH') { Write-Output '[ok] unauthenticated PING rejected with NOAUTH' }
else { Write-Output "[FAIL] unauthenticated PING was not rejected: $($r.Output)"; $failed = $true }

# 2. 带密码 PING 返回 PONG
$r = Invoke-RedisCli @('ping') $redisPassword
if ($r.Output -match 'PONG') { Write-Output '[ok] authenticated PING -> PONG' }
else { Write-Output "[FAIL] authenticated PING failed: $($r.Output)"; $failed = $true }

# 3. 只监听 127.0.0.1
$listeners = @(Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object LocalPort -eq $Port)
if ($listeners.Count -gt 0 -and @($listeners | Where-Object LocalAddress -ne '127.0.0.1').Count -eq 0) {
    Write-Output "[ok] listening on 127.0.0.1:$Port only"
} else {
    Write-Output "[FAIL] listener check failed: $(($listeners | ForEach-Object { "$($_.LocalAddress):$($_.LocalPort)" }) -join ', ')"; $failed = $true
}

# 4. 读写 + TTL 正常，并清理探测 key
$probeKey = 'hub:check:provision'
$set = Invoke-RedisCli @('set', $probeKey, 'ok', 'ex', '30') $redisPassword
$get = Invoke-RedisCli @('get', $probeKey) $redisPassword
$ttl = Invoke-RedisCli @('ttl', $probeKey) $redisPassword
$null = Invoke-RedisCli @('del', $probeKey) $redisPassword
if ($set.Output -match 'OK' -and $get.Output -eq 'ok' -and ($ttl.Output -match '^\d+$')) {
    Write-Output "[ok] read/write with TTL works (key=$probeKey)"
} else {
    Write-Output "[FAIL] read/write check failed: set=$($set.Output) get=$($get.Output) ttl=$($ttl.Output)"; $failed = $true
}

if ($failed) { exit 1 }
Write-Output 'Redis isolation verify passed.'
exit 0