# Is there a library in the finished app with a known security hole?
#
#   powershell -ExecutionPolicy Bypass -File tools\find-holes.ps1
#
# Asks osv.dev, the public list that GitHub uses, too. It gets only the names and versions of the libraries, and those are
# public anyway. The list of libraries comes from   gradlew :app:partsList

param([string]$Parts = (Join-Path $PSScriptRoot "../app/build/checks/parts.json"))

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
# Older Windows doesn't use it by itself.
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

$libraries = @((Get-Content $Parts -Raw | ConvertFrom-Json).components | ForEach-Object { $_.purl })
$ask = @{ queries = @($libraries | ForEach-Object { @{ package = @{ purl = $_ } } }) } | ConvertTo-Json -Depth 5
try {
    $answers = @((Invoke-RestMethod -Uri "https://api.osv.dev/v1/querybatch" -Method Post -ContentType "application/json" -Body $ask).results)
}
catch {
    Write-Host "osv.dev can't be reached right now, so nobody knows whether a library has a hole. Please try again later."
    exit 2
}
if ($answers.Count -ne $libraries.Count) { Write-Host "osv.dev gave a strange answer. Please try again later."; exit 2 }

$holes = 0
for ($i = 0; $i -lt $libraries.Count; $i++) {
    foreach ($hole in @($answers[$i].vulns | Where-Object { $_ })) {
        $holes++
        Write-Host "$($libraries[$i])   https://osv.dev/vulnerability/$($hole.id)"
    }
}
if ($holes -gt 0) { Write-Host "$holes known hole(s) in $($libraries.Count) libraries."; exit 1 }
Write-Host "$($libraries.Count) libraries, no known hole."
