param(
    [ValidateSet('migrate', 'info', 'validate', 'repair', 'baseline')]
    [string]$Action = 'migrate',

    [string]$EnvFile = ''
)

$ErrorActionPreference = 'Stop'

$moduleDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Split-Path -Parent $moduleDir
$pomPath = Join-Path $moduleDir 'pom.xml'

if ([string]::IsNullOrWhiteSpace($EnvFile)) {
    $EnvFile = Join-Path $backendDir '.env'
}

function Load-DotEnv {
    param([string]$Path)

    $values = @{}
    if (-not (Test-Path -LiteralPath $Path)) {
        return $values
    }

    foreach ($rawLine in Get-Content -LiteralPath $Path -Encoding UTF8) {
        $line = $rawLine.Trim()
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) {
            continue
        }

        $eqIndex = $line.IndexOf('=')
        if ($eqIndex -le 0) {
            continue
        }

        $key = $line.Substring(0, $eqIndex).Trim()
        $val = $line.Substring($eqIndex + 1).Trim()

        if (($val.StartsWith('"') -and $val.EndsWith('"') -and $val.Length -ge 2) -or
            ($val.StartsWith("'") -and $val.EndsWith("'") -and $val.Length -ge 2)) {
            $val = $val.Substring(1, $val.Length - 2)
        }

        $values[$key] = $val
    }

    return $values
}

function Resolve-MavenExecutable {
    $mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($mvnCmd) {
        return $mvnCmd.Source
    }

    $wrapperCache = Join-Path $env:USERPROFILE '.m2\wrapper\dists'
    if (Test-Path -LiteralPath $wrapperCache) {
        $cachedMvn = Get-ChildItem -LiteralPath $wrapperCache -Recurse -Filter 'mvn.cmd' -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1 -ExpandProperty FullName
        if ($cachedMvn) {
            return $cachedMvn
        }
    }

    $fallbackWrapper = Join-Path $backendDir 'auth\mvnw.cmd'
    if (Test-Path -LiteralPath $fallbackWrapper) {
        return $fallbackWrapper
    }

    throw 'Could not find Maven (mvn, cached Maven wrapper, or backend\auth\mvnw.cmd).'
}

$envValues = Load-DotEnv -Path $EnvFile

$datasourceUrl = if ($env:SPRING_DATASOURCE_URL) { $env:SPRING_DATASOURCE_URL } else { $envValues['SPRING_DATASOURCE_URL'] }
$datasourceUser = if ($env:SPRING_DATASOURCE_USERNAME) { $env:SPRING_DATASOURCE_USERNAME } else { $envValues['SPRING_DATASOURCE_USERNAME'] }
$datasourcePassword = if ($env:SPRING_DATASOURCE_PASSWORD) { $env:SPRING_DATASOURCE_PASSWORD } else { $envValues['SPRING_DATASOURCE_PASSWORD'] }

$missing = @()
if ([string]::IsNullOrWhiteSpace($datasourceUrl)) { $missing += 'SPRING_DATASOURCE_URL' }
if ([string]::IsNullOrWhiteSpace($datasourceUser)) { $missing += 'SPRING_DATASOURCE_USERNAME' }
if ([string]::IsNullOrWhiteSpace($datasourcePassword)) { $missing += 'SPRING_DATASOURCE_PASSWORD' }

if ($missing.Count -gt 0) {
    throw "Missing required datasource settings: $($missing -join ', '). Configure them in '$EnvFile' or process environment variables."
}

$mavenExecutable = Resolve-MavenExecutable
Write-Host "Running Flyway '$Action' against $datasourceUrl (user: $datasourceUser)..." -ForegroundColor Cyan

$mavenArgs = @(
    '-f', $pomPath,
    "-Dflyway.url=$datasourceUrl",
    "-Dflyway.user=$datasourceUser",
    "-Dflyway.password=$datasourcePassword",
    "flyway:$Action"
)

& $mavenExecutable @mavenArgs
exit $LASTEXITCODE
