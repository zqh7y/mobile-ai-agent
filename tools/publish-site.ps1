# Puts the privacy policy, the terms, the accessibility statement and the contact page on the web, free, with GitHub Pages:
#
#   powershell -ExecutionPolicy Bypass -File tools\publish-site.ps1
#
# It makes a small second repository that everybody can see. Only the pages from the folder "site" go there, nothing else of the
# project. Run it again whenever a text has changed.

param([string]$Repo = "show-once-pages")

$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$gradle = if ($env:OS -eq "Windows_NT") { ".\gradlew.bat" } else { "./gradlew" }

# Stops as long as your name or the mailbox is missing in config/owner.properties.
& $gradle -q -PforStore site
if ($LASTEXITCODE -ne 0) { Write-Host "The pages aren't ready. The lines above say what is missing."; exit 1 }

$login = gh api user --jq .login
if ($LASTEXITCODE -ne 0) { Write-Host "Please log in to GitHub first:   gh auth login"; exit 1 }
$number = gh api user --jq .id

Write-Host "This makes github.com/$login/$Repo public, with your legal name and the app's mailbox in the texts."
if ((Read-Host "Type yes to go on") -cne "yes") { Write-Host "Nothing was published."; exit 1 }

$address = "https://github.com/$login/$Repo.git"
$work = Join-Path ([IO.Path]::GetTempPath()) ("site-" + [Guid]::NewGuid().ToString("N"))
try {
    # A new repository every time would lose the address, so only the first run makes one.
    $ErrorActionPreference = "Continue"
    gh repo view "$login/$Repo" 2>&1 | Out-Null
    $exists = $LASTEXITCODE -eq 0
    $ErrorActionPreference = "Stop"
    if ($exists) {
        git clone -q $address $work
        if ($LASTEXITCODE -ne 0) { Write-Host "The pages that are online couldn't be fetched."; exit 1 }
        # Pages that don't exist any more go away.
        Get-ChildItem $work -Force | Where-Object { $_.Name -ne ".git" } | Remove-Item -Recurse -Force
    }
    else {
        gh repo create "$login/$Repo" --public --description "Privacy policy, terms and contact" | Out-Null
        if ($LASTEXITCODE -ne 0) { Write-Host "GitHub didn't make the repository."; exit 1 }
        git init -q -b main $work
        git -C $work remote add origin $address
    }
    Get-ChildItem "site" -Force | Copy-Item -Destination $work -Recurse -Force

    git -C $work add -A
    git -C $work diff --cached --quiet
    if ($LASTEXITCODE -eq 0) { Write-Host "Nothing has changed since the last time." }
    else {
        git -C $work -c "user.name=$login" -c "user.email=$number+$login@users.noreply.github.com" commit -q -m "Pages"
        git -C $work push -q origin HEAD:main
        if ($LASTEXITCODE -ne 0) { Write-Host "The pages couldn't be sent. If GitHub asks who you are, run:   gh auth setup-git"; exit 1 }
    }

    # Says no when it is switched on already, and that is fine.
    $ErrorActionPreference = "Continue"
    gh api -X POST "repos/$login/$Repo/pages" -f "source[branch]=main" -f "source[path]=/" 2>&1 | Out-Null
    $ErrorActionPreference = "Stop"
}
finally {
    Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
}

$at = "https://$($login.ToLower()).github.io/$Repo"
Write-Host ""
Write-Host "Done. In a few minutes the pages are here:"
Write-Host "  $at/en/privacy.html    (goes into the Play Console as the privacy policy)"
Write-Host "  $at/ru/privacy.html"
Write-Host "  $at/                   (goes into the store page as the website)"
Write-Host "Open them once on your phone before you go on."
