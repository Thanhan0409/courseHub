param(
    [string]$EnvFile = '',
    [string]$OutputSql = ''
)

$ErrorActionPreference = 'Stop'

$bootstrapDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Split-Path -Parent $bootstrapDir

if ([string]::IsNullOrWhiteSpace($EnvFile)) {
    $EnvFile = Join-Path $backendDir '.env'
}

if ([string]::IsNullOrWhiteSpace($OutputSql)) {
    $runDir = Join-Path $backendDir '.run'
    New-Item -ItemType Directory -Path $runDir -Force | Out-Null
    $OutputSql = Join-Path $runDir 'bootstrap-schemas.generated.sql'
}

if (-not (Test-Path -LiteralPath $EnvFile)) {
    throw "Env file not found at '$EnvFile'. Copy backend/.env.example to backend/.env first."
}

$envValues = @{}
foreach ($rawLine in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
    $line = $rawLine.Trim()
    if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) { continue }
    $eqIndex = $line.IndexOf('=')
    if ($eqIndex -le 0) { continue }
    $key = $line.Substring(0, $eqIndex).Trim()
    $val = $line.Substring($eqIndex + 1).Trim()
    if (($val.StartsWith('"') -and $val.EndsWith('"') -and $val.Length -ge 2) -or
        ($val.StartsWith("'") -and $val.EndsWith("'") -and $val.Length -ge 2)) {
        $val = $val.Substring(1, $val.Length - 2)
    }
    $envValues[$key] = $val
}

function Get-Setting {
    param([string]$Key, [string]$DefaultValue = '')
    $procVal = [Environment]::GetEnvironmentVariable($Key, 'Process')
    if (-not [string]::IsNullOrWhiteSpace($procVal)) { return $procVal }
    if ($envValues.ContainsKey($Key) -and -not [string]::IsNullOrWhiteSpace($envValues[$Key])) {
        return $envValues[$Key]
    }
    return $DefaultValue
}

$authUser = Get-Setting 'AUTH_DB_USERNAME' 'CH_AUTH'
$authPass = Get-Setting 'AUTH_DB_PASSWORD'
$usersUser = Get-Setting 'USERS_DB_USERNAME' 'CH_USERS'
$usersPass = Get-Setting 'USERS_DB_PASSWORD'
$coursesUser = Get-Setting 'COURSES_DB_USERNAME' 'CH_COURSES'
$coursesPass = Get-Setting 'COURSES_DB_PASSWORD'

$missing = @()
if ([string]::IsNullOrWhiteSpace($authPass)) { $missing += 'AUTH_DB_PASSWORD' }
if ([string]::IsNullOrWhiteSpace($usersPass)) { $missing += 'USERS_DB_PASSWORD' }
if ([string]::IsNullOrWhiteSpace($coursesPass)) { $missing += 'COURSES_DB_PASSWORD' }

if ($missing.Count -gt 0) {
    throw "Missing required DB password variables in '$EnvFile': $($missing -join ', ')"
}

$sqlContent = @"
-- Generated from backend/.env (gitignored under backend/.run/)
-- Run ONCE as SYSTEM / SYSDBA on FREEPDB1 (SQL Developer / SQLcl / SQL*Plus)
DECLARE
    PROCEDURE ensure_service_schema(p_username IN VARCHAR2, p_password IN VARCHAR2) IS
        v_count NUMBER;
        v_user  VARCHAR2(128) := UPPER(TRIM(p_username));
    BEGIN
        SELECT COUNT(*) INTO v_count FROM dba_users WHERE username = v_user;
        IF v_count = 0 THEN
            EXECUTE IMMEDIATE
                'CREATE USER ' || v_user ||
                ' IDENTIFIED BY "' || p_password || '"' ||
                ' DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP QUOTA UNLIMITED ON USERS';
        ELSE
            EXECUTE IMMEDIATE 'ALTER USER ' || v_user || ' IDENTIFIED BY "' || p_password || '"';
        END IF;
        EXECUTE IMMEDIATE 'GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE VIEW TO ' || v_user;
        EXECUTE IMMEDIATE 'ALTER USER ' || v_user || ' QUOTA UNLIMITED ON USERS';
    END;
BEGIN
    ensure_service_schema('$authUser', '$authPass');
    ensure_service_schema('$usersUser', '$usersPass');
    ensure_service_schema('$coursesUser', '$coursesPass');
END;
/
"@

Set-Content -LiteralPath $OutputSql -Value $sqlContent -Encoding UTF8
Write-Host "Generated gitignored DBA bootstrap SQL at: $OutputSql" -ForegroundColor Green
Write-Host "Run it ONCE as SYSTEM/SYSDBA on FREEPDB1 (SQL Developer, SQLcl, or SQL*Plus), then run '.\dev.ps1 migrate'." -ForegroundColor Cyan
