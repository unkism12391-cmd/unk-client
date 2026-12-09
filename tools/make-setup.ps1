# Builds dist\UNK-Client-Setup.exe: the installed UNK Client app plus the latest dist\app.asar and
# dist\unkclient.jar, zipped and wrapped by Windows' built-in IExpress. Run tools\build.ps1 first.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$app = "$env:LOCALAPPDATA\Programs\UNK Client"
$inst = Join-Path $root 'installer'
$stage = Join-Path $inst 'stage\UNK Client'
$work = 'C:\unkiex' # IExpress fails on paths with spaces

Remove-Item -Recurse -Force (Join-Path $inst 'stage') -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $stage | Out-Null
robocopy $app $stage /E /NFL /NDL /NJH /NJS /NP /XF '*.backup-*' '*.original' 'app.asar.before-phone' 'Uninstall UNK Client.exe' | Out-Null
Copy-Item (Join-Path $root 'dist\app.asar') "$stage\resources\app.asar" -Force
Copy-Item (Join-Path $root 'dist\unkclient.jar') "$stage\resources\mod\unkclient.jar" -Force

$zip = Join-Path $inst 'unkclient.zip'
Remove-Item $zip -ErrorAction SilentlyContinue
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($stage, $zip, [IO.Compression.CompressionLevel]::Optimal, $false)

Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
New-Item -ItemType Directory $work | Out-Null
Copy-Item (Join-Path $inst 'install.ps1'), $zip $work
@"
[Version]
Class=IEXPRESS
SEDVersion=3
[Options]
PackagePurpose=InstallApp
ShowInstallProgramWindow=1
HideExtractAnimation=0
UseLongFileName=1
InsideCompressed=0
CAB_FixedSize=0
CAB_ResvCodeSigning=0
RebootMode=N
InstallPrompt=
DisplayLicense=
FinishMessage=
TargetName=$work\UNK-Client-Setup.exe
FriendlyName=UNK Client Setup
AppLaunched=powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File install.ps1
PostInstallCmd=<None>
AdminQuietInstCmd=
UserQuietInstCmd=
SourceFiles=SourceFiles
[Strings]
FILE0="install.ps1"
FILE1="unkclient.zip"
[SourceFiles]
SourceFiles0=$work\
[SourceFiles0]
%FILE0%=
%FILE1%=
"@ | Set-Content "$work\setup.sed" -Encoding ASCII
$p = Start-Process "$env:WINDIR\System32\iexpress.exe" -ArgumentList '/N', '/Q', "$work\setup.sed" -PassThru -Wait
if ($p.ExitCode -ne 0) { throw "IExpress failed ($($p.ExitCode))" }
Move-Item "$work\UNK-Client-Setup.exe" (Join-Path $root 'dist\UNK-Client-Setup.exe') -Force
Remove-Item -Recurse -Force $work, (Join-Path $inst 'stage')
Write-Host "Built dist\UNK-Client-Setup.exe"
