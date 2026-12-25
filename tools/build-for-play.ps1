# Builds the file for Google Play and signs it with your key:
#
#   powershell -ExecutionPolicy Bypass -File tools\build-for-play.ps1
#
# It needs your name and the mailbox in config/owner.properties, and the key from tools\make-upload-key.ps1. Every check runs
# first. If one of them is red, there is no file.

param([string]$Key = (Join-Path (Join-Path $HOME ".show-once") "upload.jks"))

$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

if (-not (Test-Path $Key)) {
    Write-Host "There is no key yet. Make it first:   powershell -ExecutionPolicy Bypass -File tools\make-upload-key.ps1"
    exit 1
}

function Find-Tool([string]$name) {
    $places = @()
    if ($env:JAVA_HOME) { $places += (Join-Path $env:JAVA_HOME "bin") }
    if ($env:ProgramFiles) { $places += (Join-Path $env:ProgramFiles "Android/Android Studio/jbr/bin") }
    foreach ($p in $places) {
        foreach ($file in @("$name.exe", $name)) {
            $full = Join-Path $p $file
            if (Test-Path $full -PathType Leaf) { return $full }
        }
    }
    $found = Get-Command $name -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($found) { return $found.Source }
    Write-Host "Java wasn't found. Install it first:   winget install EclipseAdoptium.Temurin.21.JDK"
    exit 1
}

function Read-Password([string]$ask) {
    $secret = Read-Host $ask -AsSecureString
    $at = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($at) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($at) }
}

$jarsigner = Find-Tool "jarsigner"
$gradle = if ($env:OS -eq "Windows_NT") { ".\gradlew.bat" } else { "./gradlew" }

# Google Play never takes a number twice. The minutes since the beginning of 2026 only ever go up.
$start = New-Object DateTime 2026, 1, 1, 0, 0, 0, ([DateTimeKind]::Utc)
$number = [int][Math]::Floor(([DateTime]::UtcNow - $start).TotalMinutes)

Write-Host "Looking for passwords and keys in the history."
& (Join-Path $PSScriptRoot "find-secrets.ps1")
if ($LASTEXITCODE -ne 0) { Write-Host "So there is no file yet. The lines above say why."; exit 1 }

Write-Host "Building and checking. This takes a while."
& $gradle -PforStore "-PversionCode=$number" verify :app:bundleRelease
if ($LASTEXITCODE -ne 0) { Write-Host "Something is red, so there is no file. The lines above say what it is."; exit 1 }

Write-Host "Looking for known security holes in the libraries."
& (Join-Path $PSScriptRoot "find-holes.ps1")
if ($LASTEXITCODE -ne 0) { Write-Host "So there is no file yet. The lines above say why."; exit 1 }

$bundle = "app/build/outputs/bundle/release/app-release.aab"
$version = (Select-String -Path "app/build.gradle.kts" -Pattern 'versionName = "([^"]+)"').Matches[0].Groups[1].Value
$folder = "build/play"
$ready = "$folder/show-once-$version.aab"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
Copy-Item $bundle $ready -Force

# Only this tool gets the password. The build above never sees it.
$env:SHOW_ONCE_KEY = Read-Password "Password of your key"
try {
    & $jarsigner -keystore $Key -storepass:env SHOW_ONCE_KEY -sigalg SHA256withRSA -digestalg SHA-256 $ready upload | Out-Null
    $signed = $LASTEXITCODE -eq 0
}
finally {
    Remove-Item Env:SHOW_ONCE_KEY -ErrorAction SilentlyContinue
}
if (-not $signed) {
    Remove-Item $ready
    Write-Host "The file couldn't be signed. Was the password right?"
    exit 1
}
& $jarsigner -verify $ready | Out-Null
if ($LASTEXITCODE -ne 0) { Remove-Item $ready; Write-Host "The signature doesn't fit. Please try again."; exit 1 }

Write-Host ""
# Which libraries are in this version. Needed on the day when a hole is found in one of them.
Copy-Item "app/build/checks/parts.json" "$folder/show-once-$version.parts.json" -Force

Write-Host "Done: $ready"
Write-Host "Keep the .parts.json next to it. It says which libraries are inside."
Write-Host "Upload it in the Play Console: Test and release > Testing > Internal testing > Create new release."
