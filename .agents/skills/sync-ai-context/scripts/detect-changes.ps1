<#
.SYNOPSIS
    Detects changed CourseHub files relative to a base Git ref (plus working tree)
    and lists which docs/ai-context/*.md files should be reviewed for updates.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .agents/skills/sync-ai-context/scripts/detect-changes.ps1
    powershell -ExecutionPolicy Bypass -File .agents/skills/sync-ai-context/scripts/detect-changes.ps1 -BaseRef main
#>
param(
    [string]$BaseRef = "dev"
)

$ErrorActionPreference = "Stop"

function Resolve-BaseRef {
    param([string]$Preferred)
    $candidates = @($Preferred, "origin/$Preferred", "dev", "origin/dev", "develop", "origin/develop", "main", "origin/main", "HEAD~1")
    foreach ($candidate in $candidates) {
        git rev-parse --verify --quiet $candidate 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) {
            return $candidate
        }
    }
    return $null
}

$resolvedBase = Resolve-BaseRef -Preferred $BaseRef
$changedPaths = New-Object System.Collections.Generic.HashSet[string]

if ($resolvedBase) {
    $committed = git diff --name-only "$resolvedBase...HEAD" 2>$null
    foreach ($line in $committed) {
        if ($line -and $line.Trim()) { [void]$changedPaths.Add($line.Trim()) }
    }
}

$workingTree = git status --porcelain -uall 2>$null
foreach ($line in $workingTree) {
    if ($line -and $line.Length -ge 4) {
        $path = $line.Substring(3).Trim()
        if ($path -match ' -> (.+)$') {
            $path = $Matches[1].Trim()
        }
        if ($path) { [void]$changedPaths.Add($path) }
    }
}

$filteredPaths = @($changedPaths | Where-Object {
    $_ -notmatch '^docs/ai-context(/|$)' -and $_ -notmatch '^\.agents(/|$)'
} | Sort-Object)

$impactedDocs = New-Object System.Collections.Generic.HashSet[string]

foreach ($p in $filteredPaths) {
    # Project overview triggers
    if ($p -match '(^|/)pom\.xml$' -or $p -match '^frontend/package\.json$' -or $p -match '^backend/[^/]+/src/main/java/.*Application\.java$' -or $p -match 'README\.md$') {
        [void]$impactedDocs.Add("docs/ai-context/project-overview.md")
    }

    # Architecture triggers
    if ($p -match '^backend/pom\.xml$' -or $p -match '^backend/api-gateway/' -or $p -match 'application\.(properties|ya?ml)$' -or $p -match 'SecurityConfig|JwtConfig|CorsConfiguration' -or $p -match '^frontend/src/router/') {
        [void]$impactedDocs.Add("docs/ai-context/architecture.md")
    }

    # Backend architecture triggers
    if ($p -match '^backend/.+\.(java|xml|properties|ya?ml)$') {
        [void]$impactedDocs.Add("docs/ai-context/backend-architecture.md")
    }

    # Frontend architecture triggers
    if ($p -match '^frontend/(src/|vite\.config\.ts|index\.html|\.env\.example)') {
        [void]$impactedDocs.Add("docs/ai-context/frontend-architecture.md")
    }

    # Database schema triggers
    if ($p -match '(entity|model|repository|migration|db/|flyway|liquibase)' -or $p -match '\.sql$' -or $p -match 'application\.(properties|ya?ml)$' -or $p -match 'backend/[^/]+/pom\.xml$') {
        [void]$impactedDocs.Add("docs/ai-context/database-schema.md")
    }

    # API conventions triggers
    if ($p -match '(controller|dto|exception|SecurityConfig|GatewayCorsConfiguration)' -or $p -match '^backend/api-gateway/src/main/resources/application\.properties$' -or $p -match '^frontend/src/(api|dtos)/') {
        [void]$impactedDocs.Add("docs/ai-context/api-conventions.md")
    }

    # Coding conventions triggers
    if ($p -match '(eslint\.config|tsconfig|git_convention|AGENTS\.md|ExceptionHandler|src/test/)') {
        [void]$impactedDocs.Add("docs/ai-context/coding-conventions.md")
    }
}

Write-Output "=== CourseHub AI-Context Sync Detector ==="
if ($resolvedBase) {
    Write-Output "Base ref compared : $resolvedBase...HEAD (+ working tree)"
} else {
    Write-Output "Base ref compared : Working tree only (no base ref found)"
}
Write-Output ""

Write-Output "Changed non-doc files ($($filteredPaths.Count)):"
if ($filteredPaths.Count -eq 0) {
    Write-Output "  (none)"
} else {
    foreach ($p in $filteredPaths) {
        Write-Output "  - $p"
    }
}

Write-Output ""
$sortedDocs = @($impactedDocs | Sort-Object)
Write-Output "Impacted docs/ai-context files ($($sortedDocs.Count)):"
if ($sortedDocs.Count -eq 0) {
    Write-Output "  (none)"
} else {
    foreach ($d in $sortedDocs) {
        Write-Output "  - $d"
    }
}
