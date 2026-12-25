# Makes the key that proves to Google Play that an update really comes from you. Run it once, on your own PC:
#
#   powershell -ExecutionPolicy Bypass -File tools\make-upload-key.ps1
#
# You choose the password. It isn't stored, shown or sent anywhere. The key lies outside the project, so it can never end up
# on GitHub.

param([string]$Folder = (Join-Path $HOME ".show-once"))

$ErrorActionPreference = "Stop"
$key = Join-Path $Folder "upload.jks"

if (Test-Path $key) {
    Write-Host "There is already a key: $key"
    Write-Host "Nothing was changed. If you make a new one, Google Play doesn't accept your updates until you ask them to change it."
    exit 1
}

# Java comes with a tool for keys. Android Studio brings its own Java along.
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

$keytool = Find-Tool "keytool"

Write-Host "Choose a password for the key: 12 letters or more, only English letters, digits and signs."
Write-Host "Make it in your password manager and save it there first."
$password = Read-Password "Password"
if ($password.Length -lt 12) { Write-Host "That is too short. Nothing was made."; exit 1 }
if ($password -cnotmatch '^[\x21-\x7E]+$') { Write-Host "Only English letters, digits and signs, please, and no spaces. Nothing was made."; exit 1 }
if ($password -cne (Read-Password "The same again")) { Write-Host "The two aren't the same. Nothing was made."; exit 1 }

New-Item -ItemType Directory -Force -Path $Folder | Out-Null
$env:SHOW_ONCE_KEY = $password
try {
    & $keytool -genkeypair -keystore $key -storetype PKCS12 -storepass:env SHOW_ONCE_KEY -alias upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=show-once upload"
    if ($LASTEXITCODE -ne 0) { Write-Host "Something went wrong. Nothing was made."; exit 1 }
}
finally {
    Remove-Item Env:SHOW_ONCE_KEY -ErrorAction SilentlyContinue
}

Write-Host ""
Write-Host "Done: $key"
Write-Host "Now do these two things right away:"
Write-Host "  1. Copy the file to a second place that isn't on this PC, for example a USB stick in a drawer."
Write-Host "  2. Look into your password manager: is the password really there?"
Write-Host "Never send the file or the password to anybody. Not even to Google."
Write-Host "If the key is ever lost, Google can change it for you: Play Console > your app > App integrity."
