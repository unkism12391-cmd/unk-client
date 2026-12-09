# Builds UNK Client: the in-game mod (mod/) and the launcher archive (launcher/).
# Output goes to dist/:  dist/app.asar  and  dist/unkclient.jar
# Add -Install to copy both into the installed UNK Client (close UNK Client first).
param([switch]$Install)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$dist = Join-Path $root 'dist'
$gradle = Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.2.1-bin\*\gradle-9.2.1\bin\gradle.bat" | Select-Object -First 1 -ExpandProperty FullName
$installed = "$env:LOCALAPPDATA\Programs\UNK Client"
$electron = Join-Path $installed 'UNK Client.exe'

New-Item -ItemType Directory -Force $dist | Out-Null

Write-Host 'Checking launcher JavaScript...'
$env:ELECTRON_RUN_AS_NODE = '1'
Get-ChildItem (Join-Path $root 'launcher\src') -Recurse -Filter *.js | Where-Object { $_.FullName -notmatch '\\vendor\\' } | ForEach-Object {
    # Piping the output makes PowerShell wait for the (GUI-type) exe and set its exit code.
    $out = & $electron --check $_.FullName 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw "Syntax error in $($_.FullName)`n$out" }
}
Remove-Item Env:ELECTRON_RUN_AS_NODE

Write-Host 'Building the mod...'
Push-Location (Join-Path $root 'mod')
& $gradle build --console=plain -q
if ($LASTEXITCODE -ne 0) { Pop-Location; throw 'Mod build failed' }
Pop-Location
$jar = Get-ChildItem (Join-Path $root 'mod\build\libs') -Filter 'unkclient-*.jar' | Where-Object Name -notmatch 'sources' | Sort-Object LastWriteTime | Select-Object -Last 1
Copy-Item $jar.FullName (Join-Path $dist 'unkclient.jar') -Force

Write-Host 'Packing the launcher...'
python -I (Join-Path $root 'tools\asar.py') pack (Join-Path $root 'launcher') (Join-Path $dist 'app.asar')
if ($LASTEXITCODE -ne 0) { throw 'Packing failed' }

Write-Host "Built: $dist\app.asar and $dist\unkclient.jar"

if ($Install) {
    if (Get-Process 'UNK Client' -ErrorAction SilentlyContinue) { throw 'Close UNK Client first.' }
    $res = Join-Path $installed 'resources'
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    Copy-Item "$res\app.asar" "$res\app.asar.backup-$stamp"
    Copy-Item "$res\mod\unkclient.jar" "$res\mod\unkclient.jar.backup-$stamp"
    Copy-Item (Join-Path $dist 'app.asar') "$res\app.asar" -Force
    Copy-Item (Join-Path $dist 'unkclient.jar') "$res\mod\unkclient.jar" -Force
    # Make sure the copies really landed (a running UNK Client can hold files open).
    foreach ($pair in @(@('app.asar', "$res\app.asar"), @('unkclient.jar', "$res\mod\unkclient.jar"))) {
        if ((Get-FileHash (Join-Path $dist $pair[0])).Hash -ne (Get-FileHash $pair[1]).Hash) { throw "$($pair[0]) didn't copy. Close UNK Client and try again." }
    }
    Write-Host "Installed. Backups end in .backup-$stamp"
}

