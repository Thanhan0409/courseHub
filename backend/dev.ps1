param(
    [Parameter(Position = 0)]
    [ValidateSet('up', 'down', 'restart', 'status', 'logs', 'build', 'migrate', 'migrate-info', 'migrate-validate')]
    [string]$Action = 'status',

    [Parameter(Position = 1)]
    [string]$Service = '',

    [string[]]$Only = @(),
    [string[]]$Exclude = @(),
    [switch]$Build,
    [switch]$Migrate,
    [int]$TimeoutSeconds = 90,
    [int]$Tail = 100,
    [switch]$Follow,
    [switch]$Err,
    [string]$EnvFile = ''
)

$ErrorActionPreference = 'Stop'

$backendDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$registryPath = Join-Path $backendDir 'scripts\services.json'
$runDir = Join-Path $backendDir '.run'
$pidDir = Join-Path $runDir 'pids'
$logDir = Join-Path $runDir 'logs'
$rootPom = Join-Path $backendDir 'pom.xml'

if ([string]::IsNullOrWhiteSpace($EnvFile)) {
    $EnvFile = Join-Path $backendDir '.env'
}

#region 1. Environment & Registry Helpers

function Import-DotEnv {
    param([string]$Path)

    if (-not (Test-Path -LiteralPath $Path)) {
        return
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

        # Keep variables explicitly set in the current terminal session
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($key, 'Process'))) {
            [Environment]::SetEnvironmentVariable($key, $val, 'Process')
        }
    }
}

function Normalize-NameList {
    param([string[]]$Items)

    $result = @()
    foreach ($item in $Items) {
        if ([string]::IsNullOrWhiteSpace($item)) {
            continue
        }
        foreach ($part in ($item -split ',')) {
            $trimmed = $part.Trim()
            if (-not [string]::IsNullOrWhiteSpace($trimmed)) {
                $result += $trimmed
            }
        }
    }
    return $result
}

function Get-AllServices {
    if (-not (Test-Path -LiteralPath $registryPath)) {
        throw "Service registry not found at '$registryPath'."
    }
    $json = Get-Content -LiteralPath $registryPath -Raw -Encoding UTF8 | ConvertFrom-Json
    return @($json.services)
}

function Get-SelectedServices {
    param(
        [array]$AllServices,
        [string[]]$OnlyList,
        [string[]]$ExcludeList
    )

    $validNames = @($AllServices | ForEach-Object { $_.name })
    $onlyNorm = Normalize-NameList -Items $OnlyList
    $excludeNorm = Normalize-NameList -Items $ExcludeList

    foreach ($name in ($onlyNorm + $excludeNorm)) {
        if ($validNames -notcontains $name) {
            throw "Unknown service '$name'. Valid services: $($validNames -join ', ')."
        }
    }

    $selected = $AllServices
    if ($onlyNorm.Count -gt 0) {
        $selected = @($selected | Where-Object { $onlyNorm -contains $_.name })
    }
    if ($excludeNorm.Count -gt 0) {
        $selected = @($selected | Where-Object { $excludeNorm -notcontains $_.name })
    }

    return @($selected)
}

function Get-ServicePort {
    param($Svc)

    $envVal = [Environment]::GetEnvironmentVariable($Svc.portEnv, 'Process')
    if (-not [string]::IsNullOrWhiteSpace($envVal)) {
        return [int]$envVal
    }
    return [int]$Svc.defaultPort
}

#endregion

#region 2. Tool & Artifact Resolution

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

function Resolve-JavaExecutable {
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if ($javaCmd) {
        return $javaCmd.Source
    }
    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME 'bin\java.exe'
        if (Test-Path -LiteralPath $candidate) {
            return $candidate
        }
    }
    throw 'Could not find Java 21 (java.exe not on PATH and JAVA_HOME not set).'
}

function Get-ServiceJarPath {
    param($Svc)

    $targetDir = Join-Path (Join-Path $backendDir $Svc.dir) 'target'
    if (-not (Test-Path -LiteralPath $targetDir)) {
        return $null
    }

    $jar = Get-ChildItem -LiteralPath $targetDir -Filter '*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notlike '*-plain.jar' -and $_.Name -notlike '*.original' } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1

    if ($jar) {
        return $jar.FullName
    }
    return $null
}

#endregion

#region 3. Process, Port & Healthcheck Helpers

function Ensure-RunDirs {
    New-Item -ItemType Directory -Path $pidDir -Force | Out-Null
    New-Item -ItemType Directory -Path $logDir -Force | Out-Null
}

function Get-PidFile {
    param([string]$Name)
    return Join-Path $pidDir "$Name.pid"
}

function Get-OutLogFile {
    param([string]$Name)
    return Join-Path $logDir "$Name.out.log"
}

function Get-ErrLogFile {
    param([string]$Name)
    return Join-Path $logDir "$Name.err.log"
}

function Get-TrackedProcess {
    param([string]$Name)

    $pidFile = Get-PidFile -Name $Name
    if (-not (Test-Path -LiteralPath $pidFile)) {
        return $null
    }

    $rawPid = (Get-Content -LiteralPath $pidFile -ErrorAction SilentlyContinue | Select-Object -First 1)
    if ([string]::IsNullOrWhiteSpace($rawPid)) {
        Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
        return $null
    }

    $procId = 0
    if (-not [int]::TryParse($rawPid.Trim(), [ref]$procId)) {
        Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
        return $null
    }

    $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if ($proc -and $proc.ProcessName -like 'java*') {
        return $proc
    }

    # Stale PID file: clean up automatically
    Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
    return $null
}

function Test-PortOpen {
    param([int]$Port)

    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect('127.0.0.1', $Port, $null, $null)
        $connected = $async.AsyncWaitHandle.WaitOne(300, $false)
        if ($connected -and $client.Connected) {
            $client.EndConnect($async)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Test-ServiceHealth {
    param($Svc)

    $port = Get-ServicePort -Svc $Svc
    $url = "http://localhost:$port$($Svc.healthPath)"
    try {
        $resp = Invoke-WebRequest -Uri $url -Method Get -TimeoutSec 2 -UseBasicParsing -ErrorAction Stop
        return ($resp.StatusCode -eq 200)
    } catch {
        return $false
    }
}

function Get-ServiceDbSettings {
    param($Svc)

    $url = [Environment]::GetEnvironmentVariable($Svc.dbUrlEnv, 'Process')
    if ([string]::IsNullOrWhiteSpace($url)) {
        $url = [Environment]::GetEnvironmentVariable('ORACLE_DATASOURCE_URL', 'Process')
    }
    if ([string]::IsNullOrWhiteSpace($url)) {
        $url = [Environment]::GetEnvironmentVariable('SPRING_DATASOURCE_URL', 'Process')
    }

    $user = [Environment]::GetEnvironmentVariable($Svc.dbUserEnv, 'Process')
    $pass = [Environment]::GetEnvironmentVariable($Svc.dbPassEnv, 'Process')

    return @{
        Url  = $url
        User = $user
        Pass = $pass
    }
}

function Assert-DbEnvConfigured {
    param([array]$Services)

    $needsDb = @($Services | Where-Object { $_.requiresDb })
    if ($needsDb.Count -eq 0) {
        return
    }

    $missing = @()
    foreach ($svc in $needsDb) {
        $db = Get-ServiceDbSettings -Svc $svc
        if ([string]::IsNullOrWhiteSpace($db.Url)) {
            $missing += "ORACLE_DATASOURCE_URL (or $($svc.dbUrlEnv))"
        }
        if ([string]::IsNullOrWhiteSpace($db.User)) {
            $missing += $svc.dbUserEnv
        }
        if ([string]::IsNullOrWhiteSpace($db.Pass)) {
            $missing += $svc.dbPassEnv
        }
    }

    $missing = @($missing | Select-Object -Unique)
    if ($missing.Count -gt 0) {
        throw "Missing Oracle schema datasource settings: $($missing -join ', '). Configure them in '$EnvFile' (see backend/.env.example) or environment variables."
    }
}

#endregion

#region 4. Core Commands

function Invoke-BuildServices {
    param([array]$Services)

    if ($Services.Count -eq 0) {
        Write-Host 'No services selected to build.' -ForegroundColor Yellow
        return
    }

    $mvn = Resolve-MavenExecutable
    $modules = ($Services | ForEach-Object { $_.dir }) -join ','
    Write-Host "Building modules ($modules) with Maven..." -ForegroundColor Cyan

    & $mvn -f $rootPom -pl $modules package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw "Maven build failed with exit code $LASTEXITCODE."
    }
}

function Invoke-Migrate {
    param(
        [string]$MigrateAction,
        [array]$Services
    )

    $dbServices = @($Services | Where-Object { $_.requiresDb })
    if ($dbServices.Count -eq 0) {
        Write-Host 'No database-backed services selected to migrate.' -ForegroundColor Yellow
        return
    }

    Assert-DbEnvConfigured -Services $dbServices
    $mvn = Resolve-MavenExecutable

    foreach ($svc in $dbServices) {
        $db = Get-ServiceDbSettings -Svc $svc
        $svcPom = Join-Path (Join-Path $backendDir $svc.dir) 'pom.xml'
        Write-Host "Running Flyway '$MigrateAction' for [$($svc.name)] (schema user: $($db.User))..." -ForegroundColor Cyan
        & $mvn -f $svcPom "-Dflyway.url=$($db.Url)" "-Dflyway.user=$($db.User)" "-Dflyway.password=$($db.Pass)" "flyway:$MigrateAction"
        if ($LASTEXITCODE -ne 0) {
            throw "Flyway '$MigrateAction' failed for '$($svc.name)' with exit code $LASTEXITCODE."
        }
    }
}

function Start-Services {
    param([array]$Services)

    if ($Services.Count -eq 0) {
        Write-Host 'No services selected to start.' -ForegroundColor Yellow
        return
    }

    Ensure-RunDirs
    Assert-DbEnvConfigured -Services $Services

    if ($Migrate) {
        Invoke-Migrate -MigrateAction 'migrate' -Services $Services
    }

    # Build all selected modules if -Build is passed, or only those missing JARs
    $toBuild = @()
    if ($Build) {
        $toBuild = $Services
    } else {
        $toBuild = @($Services | Where-Object { -not (Get-ServiceJarPath -Svc $_) })
    }
    if ($toBuild.Count -gt 0) {
        Invoke-BuildServices -Services $toBuild
    }

    $javaExe = Resolve-JavaExecutable
    $groups = $Services | Group-Object -Property startOrder | Sort-Object { [int]$_.Name }

    foreach ($group in $groups) {
        $startedInGroup = @()

        foreach ($svc in $group.Group) {
            $port = Get-ServicePort -Svc $svc
            $existing = Get-TrackedProcess -Name $svc.name
            if ($existing) {
                Write-Host "[$($svc.name)] Already running (PID $($existing.Id), port $port)." -ForegroundColor Yellow
                continue
            }

            if (Test-PortOpen -Port $port) {
                throw "Port $port is already in use by another process (required by '$($svc.name)'). Stop that process or override $($svc.portEnv)."
            }

            $jarPath = Get-ServiceJarPath -Svc $svc
            if (-not $jarPath) {
                throw "Could not find packaged JAR for '$($svc.name)'. Run '.\dev.ps1 build -Only $($svc.name)'."
            }

            $svcWorkDir = Join-Path $backendDir $svc.dir
            $outLog = Get-OutLogFile -Name $svc.name
            $errLog = Get-ErrLogFile -Name $svc.name
            $pidFile = Get-PidFile -Name $svc.name

            # Clear previous logs for a clean startup view
            '' | Set-Content -LiteralPath $outLog -Encoding UTF8
            '' | Set-Content -LiteralPath $errLog -Encoding UTF8

            Write-Host "Starting [$($svc.name)] on port $port..." -ForegroundColor Cyan
            $proc = Start-Process -FilePath $javaExe `
                -ArgumentList @('-jar', $jarPath) `
                -WorkingDirectory $svcWorkDir `
                -RedirectStandardOutput $outLog `
                -RedirectStandardError $errLog `
                -WindowStyle Hidden `
                -PassThru

            $proc.Id | Set-Content -LiteralPath $pidFile -Encoding ASCII
            $startedInGroup += @{ Service = $svc; Process = $proc; Port = $port }
        }

        if ($startedInGroup.Count -eq 0) {
            continue
        }

        # Wait for all services in this startOrder group to become healthy
        $pending = [System.Collections.ArrayList]::new()
        foreach ($entry in $startedInGroup) { [void]$pending.Add($entry) }

        $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
        while ($pending.Count -gt 0 -and (Get-Date) -lt $deadline) {
            foreach ($entry in @($pending)) {
                $svc = $entry.Service
                $proc = $entry.Process
                $proc.Refresh()

                if ($proc.HasExited) {
                    Write-Host "[$($svc.name)] Exited unexpectedly (code $($proc.ExitCode)). Last logs:" -ForegroundColor Red
                    $errLog = Get-ErrLogFile -Name $svc.name
                    $outLog = Get-OutLogFile -Name $svc.name
                    if (Test-Path -LiteralPath $errLog) { Get-Content -LiteralPath $errLog -Tail 30 }
                    if (Test-Path -LiteralPath $outLog) { Get-Content -LiteralPath $outLog -Tail 30 }
                    Remove-Item -LiteralPath (Get-PidFile -Name $svc.name) -Force -ErrorAction SilentlyContinue
                    throw "Service '$($svc.name)' failed to start."
                }

                if (Test-ServiceHealth -Svc $svc) {
                    Write-Host "[$($svc.name)] HEALTHY (PID $($proc.Id), http://localhost:$($entry.Port)$($svc.healthPath))" -ForegroundColor Green
                    $pending.Remove($entry)
                }
            }

            if ($pending.Count -gt 0) {
                Start-Sleep -Seconds 1
            }
        }

        if ($pending.Count -gt 0) {
            $timedOut = ($pending | ForEach-Object { $_.Service.name }) -join ', '
            throw "Timed out after ${TimeoutSeconds}s waiting for: $timedOut. Inspect logs via '.\dev.ps1 logs <service>'."
        }
    }

    Write-Host ''
    Show-Status -Services (Get-AllServices)

    $gatewaySvc = $Services | Where-Object { $_.name -eq 'api-gateway' } | Select-Object -First 1
    if ($gatewaySvc) {
        $gwPort = Get-ServicePort -Svc $gatewaySvc
        Write-Host "Swagger UI: http://localhost:$gwPort/api/docs" -ForegroundColor Green
    }
}

function Stop-Services {
    param([array]$Services)

    # Stop in reverse startOrder (api-gateway first, then downstream services)
    $ordered = $Services | Sort-Object -Property startOrder -Descending
    foreach ($svc in $ordered) {
        $proc = Get-TrackedProcess -Name $svc.name
        $pidFile = Get-PidFile -Name $svc.name

        if ($proc) {
            Write-Host "Stopping [$($svc.name)] (PID $($proc.Id))..." -ForegroundColor Cyan
            Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
            try { $proc.WaitForExit(5000) | Out-Null } catch {}
            Write-Host "[$($svc.name)] Stopped." -ForegroundColor Green
        } else {
            Write-Host "[$($svc.name)] Not running." -ForegroundColor DarkGray
        }

        if (Test-Path -LiteralPath $pidFile) {
            Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
        }
    }
}

function Show-Status {
    param([array]$Services)

    $rows = foreach ($svc in $Services) {
        $port = Get-ServicePort -Svc $svc
        $proc = Get-TrackedProcess -Name $svc.name
        $procState = if ($proc) { 'RUNNING' } else { 'STOPPED' }
        $pidText = if ($proc) { [string]$proc.Id } else { '-' }

        $healthState = 'DOWN'
        if (Test-ServiceHealth -Svc $svc) {
            $healthState = 'HEALTHY'
            if (-not $proc) {
                $procState = 'EXTERNAL'
            }
        } elseif ($proc) {
            $healthState = 'UNHEALTHY'
        }

        [PSCustomObject]@{
            Service = $svc.name
            Port    = $port
            PID     = $pidText
            Process = $procState
            Health  = $healthState
            URL     = "http://localhost:$port$($svc.healthPath)"
        }
    }

    $rows | Format-Table -AutoSize
}

function Show-Logs {
    param([array]$AllServices)

    if ([string]::IsNullOrWhiteSpace($Service)) {
        $names = ($AllServices | ForEach-Object { $_.name }) -join ', '
        throw "Specify a service name: '.\dev.ps1 logs <service> [-Tail 100] [-Follow] [-Err]'. Valid: $names"
    }

    $match = $AllServices | Where-Object { $_.name -eq $Service } | Select-Object -First 1
    if (-not $match) {
        $names = ($AllServices | ForEach-Object { $_.name }) -join ', '
        throw "Unknown service '$Service'. Valid: $names"
    }

    $logPath = if ($Err) { Get-ErrLogFile -Name $Service } else { Get-OutLogFile -Name $Service }
    if (-not (Test-Path -LiteralPath $logPath)) {
        throw "Log file not found at '$logPath'. Start the service first with '.\dev.ps1 up'."
    }

    Write-Host "Showing $logPath (last $Tail lines)..." -ForegroundColor Cyan
    if ($Follow) {
        Get-Content -LiteralPath $logPath -Tail $Tail -Wait
    } else {
        Get-Content -LiteralPath $logPath -Tail $Tail
    }
}

#endregion

# Main Entry Point
Import-DotEnv -Path $EnvFile
$allServices = Get-AllServices

switch ($Action) {
    'up' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Start-Services -Services $selected
    }
    'down' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Stop-Services -Services $selected
    }
    'restart' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Stop-Services -Services $selected
        Start-Services -Services $selected
    }
    'status' {
        Show-Status -Services $allServices
    }
    'logs' {
        Show-Logs -AllServices $allServices
    }
    'build' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Invoke-BuildServices -Services $selected
    }
    'migrate' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Invoke-Migrate -MigrateAction 'migrate' -Services $selected
    }
    'migrate-info' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Invoke-Migrate -MigrateAction 'info' -Services $selected
    }
    'migrate-validate' {
        $selected = Get-SelectedServices -AllServices $allServices -OnlyList $Only -ExcludeList $Exclude
        Invoke-Migrate -MigrateAction 'validate' -Services $selected
    }
}