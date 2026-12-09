# Publishes an UNK Client update to GitHub Releases. Everyone's UNK Client picks it up on next start.
#   tools\publish.ps1 -Version 2.3.0 -Notes "New emotes: ..."
# Needs the GitHub CLI (gh), signed in, and config.updateRepo set in launcher\src\config.js.
param(
    [Parameter(Mandatory)][string]$Version,
    [string]$Notes = 'New features and fixes.'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Version must look like 2.3.0' }

$config = Get-Content (Join-Path $root 'launcher\src\config.js') -Raw
$repo = [regex]::Match($config, "updateRepo:\s*'([^']*)'").Groups[1].Value
if (-not $repo) { throw 'Set updateRepo in launcher\src\config.js first.' }

# 1. The version number, so clients know this is newer.
$pkgFile = Join-Path $root 'launcher\package.json'
$pkg = Get-Content $pkgFile -Raw
$pkg = [regex]::Replace($pkg, '"version":\s*"[^"]*"', "`"version`": `"$Version`"")
[IO.File]::WriteAllText($pkgFile, $pkg, (New-Object Text.UTF8Encoding $false))

# 2. Build.
& (Join-Path $PSScriptRoot 'build.ps1')

# 3. Fingerprints and the manifest clients read.
$dist = Join-Path $root 'dist'
$files = [ordered]@{}
foreach ($name in 'app.asar', 'unkclient.jar') {
    $f = Join-Path $dist $name
    $files[$name] = [ordered]@{ sha256 = (Get-FileHash $f -Algorithm SHA256).Hash.ToLower(); size = (Get-Item $f).Length }
}
$manifest = [ordered]@{ version = $Version; notes = $Notes; files = $files }
$latest = Join-Path $dist 'latest.json'
[IO.File]::WriteAllText($latest, ($manifest | ConvertTo-Json -Depth 5), (New-Object Text.UTF8Encoding $false))

# 4. A fresh installer for new people, then the release itself.
& (Join-Path $PSScriptRoot 'make-setup.ps1')
$gh = if (Get-Command gh -ErrorAction SilentlyContinue) { 'gh' } else { 'C:\Program Files\GitHub CLI\gh.exe' }
& $gh release create "v$Version" (Join-Path $dist 'latest.json') (Join-Path $dist 'app.asar') (Join-Path $dist 'unkclient.jar') (Join-Path $dist 'UNK-Client-Setup.exe') `
    --repo $repo --title "UNK Client $Version" --notes $Notes
if ($LASTEXITCODE -ne 0) { throw 'gh release create failed' }
Write-Host "Published UNK Client $Version to https://github.com/$repo/releases"
