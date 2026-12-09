# UNK music helper. Reads what's playing through Windows' media controls (the same thing your
# keyboard's media keys use), so it works with the Spotify and Apple Music desktop apps without
# logging in. Prints one JSON object per line; reads commands (toggle, next, prev) from stdin.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime

$asTaskGeneric = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1

function Await($op, [Type]$type) {
    $task = $asTaskGeneric.MakeGenericMethod($type).Invoke($null, @($op))
    if (-not $task.Wait(3000)) { throw 'timed out' }
    $task.Result
}

$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asStreamForRead = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [Type[]]@([Windows.Storage.Streams.IInputStream]))
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
$propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
$manager = Await ($managerType::RequestAsync()) $managerType

function Get-Session {
    # Prefer Spotify or Apple Music; otherwise whatever Windows thinks is playing.
    $sessions = @($manager.GetSessions())
    $music = $sessions | Where-Object { $_.SourceAppUserModelId -match 'spotify|applemusic|AppleInc\.' }
    $playing = $music | Where-Object { $_.GetPlaybackInfo().PlaybackStatus -eq 'Playing' } | Select-Object -First 1
    if ($playing) { return $playing }
    if ($music) { return @($music)[0] }
    return $manager.GetCurrentSession()
}

function App-Name($id) {
    if ($id -match 'spotify') { return 'Spotify' }
    if ($id -match 'applemusic|AppleInc\.') { return 'Apple Music' }
    return ($id -replace '\.exe$', '' -replace '!.*$', '')
}

function Read-Cover($props) {
    try {
        if (-not $props.Thumbnail) { return $null }
        $stream = Await ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
        # PowerShell can't call the stream's own methods, so it goes through .NET's stream wrapper.
        $net = $asStreamForRead.Invoke($null, @($stream))
        $ms = New-Object System.IO.MemoryStream
        $net.CopyTo($ms)
        $net.Dispose()
        if ($ms.Length -eq 0 -or $ms.Length -gt 4MB) { return $null }
        return [Convert]::ToBase64String($ms.ToArray())
    } catch { return $null }
}

$stdin = New-Object System.IO.StreamReader([Console]::OpenStandardInput())
$pending = $stdin.ReadLineAsync()
$lastKey = ''
$lastBeat = [DateTime]::MinValue

while ($true) {
    # Commands from the launcher.
    if ($pending.IsCompleted) {
        $cmd = $pending.Result
        if ($null -eq $cmd) { break } # launcher closed
        try {
            $s = Get-Session
            if ($s) {
                switch ($cmd.Trim()) {
                    'toggle' { $null = Await ($s.TryTogglePlayPauseAsync()) ([bool]) }
                    'next' { $null = Await ($s.TrySkipNextAsync()) ([bool]) }
                    'prev' { $null = Await ($s.TrySkipPreviousAsync()) ([bool]) }
                }
            }
        } catch { }
        $pending = $stdin.ReadLineAsync()
    }

    try {
        $s = Get-Session
        if (-not $s) {
            $out = @{ type = 'state'; active = $false }
        } else {
            $props = Await ($s.TryGetMediaPropertiesAsync()) $propsType
            $info = $s.GetPlaybackInfo()
            $tl = $s.GetTimelineProperties()
            $key = "$($s.SourceAppUserModelId)|$($props.Artist)|$($props.Title)"
            $out = @{
                type = 'state'; active = $true
                app = App-Name $s.SourceAppUserModelId
                title = "$($props.Title)"; artist = "$($props.Artist)"; album = "$($props.AlbumTitle)"
                playing = ($info.PlaybackStatus -eq 'Playing')
                positionMs = [int64]$tl.Position.TotalMilliseconds
                durationMs = [int64]($tl.EndTime - $tl.StartTime).TotalMilliseconds
                updatedAt = $tl.LastUpdatedTime.ToUnixTimeMilliseconds()
                key = $key
            }
            if ($key -ne $lastKey) {
                $lastKey = $key
                $cover = Read-Cover $props
                [Console]::Out.WriteLine((@{ type = 'cover'; key = $key; data = $cover } | ConvertTo-Json -Compress))
            }
        }
        [Console]::Out.WriteLine(($out | ConvertTo-Json -Compress))
        [Console]::Out.Flush()
    } catch {
        [Console]::Out.WriteLine((@{ type = 'error'; message = "$_" } | ConvertTo-Json -Compress))
        [Console]::Out.Flush()
    }
    Start-Sleep -Milliseconds 500
}
