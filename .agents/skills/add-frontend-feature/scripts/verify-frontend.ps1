<#
.SYNOPSIS
    Runs CourseHub frontend verification checks (lint, type-check, build)
    from the frontend/ directory and fails fast on any error.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .agents/skills/add-frontend-feature/scripts/verify-frontend.ps1
#>
param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..\..\..")
$frontendDir = Join-Path $repoRoot "frontend"

if (-not (Test-Path (Join-Path $frontendDir "package.json"))) {
    Write-Error "Could not find frontend/package.json at $frontendDir"
    exit 1
}

function Resolve-NpmExecutable {
    foreach ($candidate in @("npm.cmd", "npm")) {
        try {
            $cmd = Get-Command $candidate -ErrorAction SilentlyContinue
            if ($cmd) { return $cmd.Source }
        } catch {
            # Ignore unreadable PATH directories (e.g., restricted sandbox folders).
        }
    }
    return "npm.cmd"
}

$npmExe = Resolve-NpmExecutable

function Invoke-NpmStep {
    param(
        [string]$Label,
        [string[]]$Arguments
    )

    Write-Output ""
    Write-Output "=== [$Label] npm $($Arguments -join ' ') ==="
    Push-Location $frontendDir
    try {
        & $npmExe @Arguments
        if ($LASTEXITCODE -ne 0) {
            throw "Step '$Label' failed with exit code $LASTEXITCODE."
        }
    } catch [System.Management.Automation.CommandNotFoundException] {
        throw "Could not find 'npm'. Ensure Node.js 22.19+ is installed and activated in your Node version manager (e.g., nvm use 22)."
    } finally {
        Pop-Location
    }
}

Write-Output "CourseHub Frontend Verification"
Write-Output "Working directory: $frontendDir"

Invoke-NpmStep -Label "Lint" -Arguments @("run", "lint")
Invoke-NpmStep -Label "Type Check" -Arguments @("run", "type-check")

if (-not $SkipBuild) {
    Invoke-NpmStep -Label "Production Build" -Arguments @("run", "build")
}

Write-Output ""
Write-Output "All frontend verification checks passed."
