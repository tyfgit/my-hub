#Requires -Version 7.0
<#
.SYNOPSIS
  my-hub 专属 Redis 实例 provisioning（幂等）：在 D:\dev\redis\instances\my-hub 生成配置与启停脚本，并启动实例。

.DESCRIPTION
  需要的环境变量：MY_HUB_REDIS_PASSWORD（缺失直接失败，无默认凭据）。
  实例配置 = 基础 redis.conf 副本 + 仓库模板 infra/redis/redis.conf.tpl 渲染后的覆盖段（同指令后者生效）。
  生成的实例目录是仓库脚本的产物，可随时删除重建；真实密码只写入本机实例目录，不进入仓库。
#>
param(
    [string]$RedisHome = 'D:\dev\redis\Redis-8.12.2-Windows-x64-msys2-with-Service',
    [string]$InstanceDir = 'D:\dev\redis\instances\my-hub',
    [int]$Port = 6380,
    [switch]$NoStart
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$redisPassword = [Environment]::GetEnvironmentVariable('MY_HUB_REDIS_PASSWORD')
if ([string]::IsNullOrWhiteSpace($redisPassword)) { throw '请设置环境变量 MY_HUB_REDIS_PASSWORD' }

$baseConf = Join-Path $RedisHome 'redis.conf'
if (-not (Test-Path -LiteralPath $baseConf)) { throw "未找到基础配置: $baseConf" }
$redisService = Join-Path $RedisHome 'RedisService.exe'
if (-not (Test-Path -LiteralPath $redisService)) { throw "未找到 RedisService.exe: $redisService" }

$scriptDir = $PSScriptRoot
$dataDir = Join-Path $InstanceDir 'data'
$logDir = Join-Path $InstanceDir 'logs'
New-Item -ItemType Directory -Force -Path $dataDir, $logDir | Out-Null

$instanceSlash = ($InstanceDir -replace '\\', '/').TrimEnd('/')
$redisHomeSlash = $RedisHome.TrimEnd('\')

# 1. 实例配置：基础配置副本 + 覆盖段
$override = (Get-Content -LiteralPath (Join-Path $scriptDir 'redis.conf.tpl') -Raw -Encoding utf8)
$override = $override.Replace('{{REDIS_PASSWORD}}', $redisPassword).Replace('{{INSTANCE_DIR_SLASH}}', $instanceSlash)
$baseText = Get-Content -LiteralPath $baseConf -Raw -Encoding utf8
$confPath = Join-Path $InstanceDir 'redis.conf'
[System.IO.File]::WriteAllText($confPath, ($baseText.TrimEnd() + "`n`n" + $override.TrimEnd() + "`n"), (New-Object System.Text.UTF8Encoding($false)))
Write-Output "[ok] redis.conf generated: $confPath"

# 2. 启停脚本（ps1 + cmd 包装，cmd 为纯 ASCII 便于双击）
$startPs1 = (Get-Content -LiteralPath (Join-Path $scriptDir 'start-redis.ps1.tpl') -Raw -Encoding utf8).Replace('{{REDIS_HOME}}', $RedisHome).Replace('{{INSTANCE_DIR}}', $InstanceDir).Replace('{{PORT}}', "$Port")
$stopPs1  = (Get-Content -LiteralPath (Join-Path $scriptDir 'stop-redis.ps1.tpl') -Raw -Encoding utf8).Replace('{{REDIS_HOME}}', $RedisHome).Replace('{{PORT}}', "$Port")
[System.IO.File]::WriteAllText((Join-Path $InstanceDir 'start-redis.ps1'), $startPs1, (New-Object System.Text.UTF8Encoding($false)))
[System.IO.File]::WriteAllText((Join-Path $InstanceDir 'stop-redis.ps1'), $stopPs1, (New-Object System.Text.UTF8Encoding($false)))

$startCmd = "@echo off`r`npwsh -NoProfile -ExecutionPolicy Bypass -File `"%~dp0start-redis.ps1`"`r`n"
$stopCmd  = "@echo off`r`npwsh -NoProfile -ExecutionPolicy Bypass -File `"%~dp0stop-redis.ps1`"`r`n"
[System.IO.File]::WriteAllText((Join-Path $InstanceDir 'start-redis.cmd'), $startCmd, [System.Text.Encoding]::ASCII)
[System.IO.File]::WriteAllText((Join-Path $InstanceDir 'stop-redis.cmd'), $stopCmd, [System.Text.Encoding]::ASCII)
Write-Output '[ok] start/stop scripts generated'

# 3. 启动（幂等：端口已在监听则跳过）
if (-not $NoStart) {
    & (Join-Path $InstanceDir 'start-redis.ps1')
}

# 4. 验收
& (Join-Path $scriptDir 'verify.ps1') -RedisHome $RedisHome -Port $Port
if ($LASTEXITCODE -ne 0) { throw 'verify.ps1 验收失败' }
Write-Output 'Redis provisioning done.'