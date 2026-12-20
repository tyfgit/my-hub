#Requires -Version 7.0
<#
.SYNOPSIS
  my-hub MySQL 实例级 provisioning（幂等）：建库 my_hub、建应用账号 my_hub@localhost（仅本库权限）。

.DESCRIPTION
  需要的环境变量（缺失时直接失败，不提供默认凭据）：
    MYSQL_ROOT_PASSWORD   运维 root 密码，仅用于本次 provisioning
    MY_HUB_DB_USER        应用账号名
    MY_HUB_DB_PASSWORD    应用账号密码

  脚本不会打印或回显任何密码；密码通过子进程环境变量 MYSQL_PWD 传给 mysql 客户端。
#>
param(
    [string]$MysqlHome = 'D:\dev\mysql\mysql-8.4.9-winx64',
    [string]$DbHost = '127.0.0.1',
    [int]$Port = 3306,
    [string]$RootUser = 'root'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Require-Env([string]$name) {
    $v = [Environment]::GetEnvironmentVariable($name)
    if ([string]::IsNullOrWhiteSpace($v)) { throw "请设置环境变量 $name" }
    return $v
}

$rootPassword = Require-Env 'MYSQL_ROOT_PASSWORD'
$appUser      = Require-Env 'MY_HUB_DB_USER'
$appPassword  = Require-Env 'MY_HUB_DB_PASSWORD'

if ($appUser -notmatch '^[a-z][a-z0-9_]{1,31}$') { throw 'MY_HUB_DB_USER 只允许小写字母数字下划线（2-32 位）' }

$mysqlExe = Join-Path $MysqlHome 'bin\mysql.exe'
if (-not (Test-Path -LiteralPath $mysqlExe)) { throw "未找到 mysql 客户端: $mysqlExe" }

$scriptDir = $PSScriptRoot

function Invoke-Mysql([string]$user, [string]$password, [string]$sql, [switch]$AllowFail) {
    $previous = $env:MYSQL_PWD
    try {
        $env:MYSQL_PWD = $password
        $output = $sql | & $mysqlExe --default-character-set=utf8mb4 -h $DbHost -P $Port -u $user 2>&1 | Out-String
        $code = $LASTEXITCODE
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue } else { $env:MYSQL_PWD = $previous }
    }
    if ($code -ne 0 -and -not $AllowFail) { throw "mysql 执行失败 (exit=$code): $($output.Trim())" }
    return [pscustomobject]@{ ExitCode = $code; Output = $output.Trim() }
}

# 1. 建库（幂等）
$createDbSql = Get-Content -LiteralPath (Join-Path $scriptDir '01-create-database.sql') -Raw -Encoding utf8
$null = Invoke-Mysql $RootUser $rootPassword $createDbSql
Write-Output '[ok] database my_hub ensured'

# 2. 建号 + 授权（模板渲染，真实密码只在内存中替换，不落盘到仓库）
$userTpl = Get-Content -LiteralPath (Join-Path $scriptDir '02-create-app-user.sql.tpl') -Raw -Encoding utf8
$userSql = $userTpl.Replace('{{DB_USER}}', $appUser).Replace('{{DB_PASSWORD}}', $appPassword)
$null = Invoke-Mysql $RootUser $rootPassword $userSql
$userSql = $null
Write-Output "[ok] user '$appUser'@'localhost' ensured and granted on my_hub.*"

# 3. 权限收敛：确认只保留 my_hub 库权限（如曾经误授其他库，一次性收回）
$revokeOtherSql = @"
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '$appUser'@'localhost';
GRANT ALL PRIVILEGES ON ``my_hub``.* TO '$appUser'@'localhost';
FLUSH PRIVILEGES;
"@
$null = Invoke-Mysql $RootUser $rootPassword $revokeOtherSql
Write-Output '[ok] privileges converged to my_hub.* only'

& (Join-Path $scriptDir 'verify.ps1') -MysqlHome $MysqlHome -DbHost $DbHost -Port $Port -AppUser $appUser
if ($LASTEXITCODE -ne 0) { throw 'verify.ps1 验收失败' }
Write-Output 'MySQL provisioning done.'