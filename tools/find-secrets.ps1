# Is there a password or a key anywhere in the history of this project?
#
#   powershell -ExecutionPolicy Bypass -File tools\find-secrets.ps1
#
# It needs gitleaks:   winget install Gitleaks.Gitleaks
# Everything happens on this computer. What is found is never shown itself, only the file and the commit.

param([string]$Gitleaks = "gitleaks")

$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

foreach ($tool in @($Gitleaks, "git")) {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        Write-Host "$tool isn't installed, so nobody looked for passwords and keys."
        Write-Host "Install it, then open PowerShell again:   winget install $(if ($tool -eq 'git') { 'Git.Git' } else { 'Gitleaks.Gitleaks' })"
        exit 2
    }
}

# A copy that was fetched without its past looks clean, whatever is in the past.
$short = & git rev-parse --is-shallow-repository
if ($LASTEXITCODE -ne 0) { Write-Host "This folder has no history, so there is nothing to look through."; exit 2 }
if ($short -ne "false") { Write-Host "Only a part of the history is here. Fetch the rest first:   git fetch --unshallow"; exit 2 }
$commits = & git rev-list --count --all
if ($LASTEXITCODE -ne 0 -or [int]$commits -eq 0) { Write-Host "There are no commits here, so there is nothing to look through."; exit 2 }

# 3 means "found something". gitleaks itself says 1 for that, but also when it couldn't look. With -m it also looks at merges,
# which it leaves out otherwise: something can be written into them, too.
& $Gitleaks git "--log-opts=--all --full-history -m" --no-banner --no-color --redact --verbose --ignore-gitleaks-allow --exit-code 3 .
$said = $LASTEXITCODE
if ($said -eq 3) {
    Write-Host "Something in the history looks like a password or a key. If it is a real one, it counts as stolen: change it first, then clean up."
    exit 1
}
if ($said -ne 0) { Write-Host "gitleaks couldn't look through the history. The lines above say why."; exit 2 }
Write-Host "$commits commits, no password and no key."
