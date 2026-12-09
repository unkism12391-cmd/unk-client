# UNK Client installer. Run by UNK-Client-Setup.exe from the folder it unpacked to.
# Installs to %LOCALAPPDATA%\Programs\UNK Client (no admin needed), adds shortcuts, and starts it.
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$target = Join-Path $env:LOCALAPPDATA 'Programs\UNK Client'

Add-Type -AssemblyName System.Windows.Forms
try {
    # Close UNK Client if it's open, so its files can be replaced.
    Get-Process 'UNK Client' -ErrorAction SilentlyContinue | ForEach-Object { $_.CloseMainWindow() | Out-Null }
    Start-Sleep -Seconds 2
    Get-Process 'UNK Client' -ErrorAction SilentlyContinue | Stop-Process -Force

    if (Test-Path $target) { Remove-Item -Recurse -Force $target }
    New-Item -ItemType Directory -Force $target | Out-Null
    Expand-Archive -Path (Join-Path $here 'unkclient.zip') -DestinationPath $target -Force

    $exe = Join-Path $target 'UNK Client.exe'
    $shell = New-Object -ComObject WScript.Shell
    foreach ($dir in @([Environment]::GetFolderPath('Desktop'), (Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs'))) {
        $lnk = $shell.CreateShortcut((Join-Path $dir 'UNK Client.lnk'))
        $lnk.TargetPath = $exe
        $lnk.WorkingDirectory = $target
        $lnk.IconLocation = "$exe,0"
        $lnk.Save()
    }
    Start-Process $exe
    # The very first start after installing can close straight away; try once more if so.
    Start-Sleep -Seconds 8
    if (-not (Get-Process -Name 'UNK Client' -ErrorAction SilentlyContinue)) { Start-Process $exe }
} catch {
    [System.Windows.Forms.MessageBox]::Show("UNK Client couldn't be installed:`n$($_.Exception.Message)", 'UNK Client', 'OK', 'Error') | Out-Null
    exit 1
}
