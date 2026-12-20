#Requires -Version 7.0
<#
.SYNOPSIS
  my-hub MySQL 隔离验收：应用账号只能访问 my_hub，访问其他库必须被拒绝。

.DESCRIPTION
  需要环境变量：MY_HUB_DB_USER / MY_HUB_DB_PASSWORD（缺失直接失败）。
#>
param(
    [string]$MysqlHome = 'D:\dev\mysql\mysql-8.4.9-winx64',
    [string]$DbHost = '127.0.0.1',
    [int]$Port = 3306,
    [string]$AppUser = '',
    [string]$ExpectedDatabase = 'my_hub',
    [string[]]$ForbiddenDatabases = @('my_jarvis')
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Require-Env([string]$name) {
    $v = [Environment]::GetEnvironmentVariable($name)
    if ([string]::IsNullOrWhiteSpace($v)) { throw "请设置环境变量 $name" }
    return $v
}

if ([string]::IsNullOrWhiteSpace($AppUser)) { $AppUser = Require-Env 'MY_HUB_DB_USER' }
$appPassword = Require-Env 'MY_HUB_DB_PASSWORD'

$mysqlExe = Join-Path $MysqlHome 'bin\mysql.exe'
if (-not (Test-Path -LiteralPath $mysqlExe)) { throw "未找到 mysql 客户端: $mysqlExe" }

$failed = $false
function Invoke-AppMysql([string]$sql) {
    $previous = $env:MYSQL_PWD
    try {
        $env:MYSQL_PWD = $appPassword
        $output = $sql | & $mysqlExe --default-character-set=utf8mb4 -h $DbHost -P $Port -u $AppUser 2>&1 | Out-String
        $code = $LASTEXITCODE
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue } else { $env:MYSQL_PWD = $previous }
    }
    return [pscustomobject]@{ ExitCode = $code; Output = $output.Trim() }
}

# 1. 账号可登录，并确认默认库 my_hub 可用
$r = Invoke-AppMysql "USE ``$ExpectedDatabase``; SELECT DATABASE() AS db, CURRENT_USER() AS who;"
if ($r.ExitCode -eq 0 -and $r.Output -match [regex]::Escape("$AppUser@localhost") -and $r.Output -match [regex]::Escape($ExpectedDatabase)) {
    Write-Output "[ok] app login: $($r.Output -replace '\s+', ' ')"
} else {
    Write-Output "[FAIL] app login failed: $($r.Output)"; $failed = $true
}

# 2. SHOW DATABASES 只能看到 my_hub 与系统库（information_schema / performance_schema 对所有账号只读可见）
$r = Invoke-AppMysql 'SHOW DATABASES;'
$visible = @($r.Output -split "`r?`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -and $_ -ne 'Database' })
$allowedSystem = @('information_schema', 'performance_schema')
$unexpected = @($visible | Where-Object { $_ -ne $ExpectedDatabase -and $allowedSystem -notcontains $_ })
if ($r.ExitCode -eq 0 -and $unexpected.Count -eq 0) {
    Write-Output "[ok] visible databases: $($visible -join ', ')"
} else {
    Write-Output "[FAIL] unexpected visible databases: $($unexpected -join ', ')"; $failed = $true
}

# 3. 访问其他项目库必须被拒绝（ERROR 1044）
foreach ($db in $ForbiddenDatabases) {
    $r = Invoke-AppMysql "USE ``$db``;"
    if ($r.ExitCode -ne 0 -and $r.Output -match '1044|denied') {
        Write-Output "[ok] access to '$db' denied"
    } else {
        Write-Output "[FAIL] access to '$db' was NOT denied: $($r.Output)"; $failed = $true
    }
}

# 4. 不得拥有建库的全局权限
$r = Invoke-AppMysql 'CREATE DATABASE `my_hub_probe_forbidden`;'
if ($r.ExitCode -ne 0) {
    Write-Output '[ok] global CREATE DATABASE denied'
} else {
    Write-Output '[FAIL] app user was able to CREATE DATABASE'; $failed = $true
}

if ($failed) { exit 1 }
Write-Output 'MySQL isolation verify passed.'
exit 0