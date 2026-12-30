# SkyGlass "Now playing" (11.12.2026): what Windows' media controls know about the music that plays (Spotify first, else any player).
# Started by the mod with Windows PowerShell; prints one JSON line when something changes and every 5 s, reads "play", "next", "prev"
# from its input. Ends when the game closes its input. Reads nothing else and sends nothing anywhere.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Wait-Op($op, [Type]$type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); [void]$t.Wait(3000); if ($t.IsCompleted) { $t.Result } else { $null } }
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
$propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
$mgr = Wait-Op ($mgrType::RequestAsync()) $mgrType
$in = [Console]::In
$read = $in.ReadLineAsync()
$last = ''; $lastAt = [DateTime]::MinValue; $artFor = ''
function Get-Session {
	$all = @($mgr.GetSessions())
	$s = $all | Where-Object { $_.SourceAppUserModelId -match 'Spotify' } | Select-Object -First 1
	if (-not $s) { $s = $mgr.GetCurrentSession() }
	$s
}
function Get-Art($props) {
	try {
		if (-not $props.Thumbnail) { return '' }
		$ws = Wait-Op ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
		$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStream', [Type[]]@([Windows.Storage.Streams.IRandomAccessStream]))
		$st = $asStream.Invoke($null, @($ws))
		$img = [System.Drawing.Image]::FromStream($st)
		$side = [Math]::Min($img.Width, $img.Height)
		$size = [Math]::Min($side, 2048)
		$bmp = New-Object System.Drawing.Bitmap $size, $size
		$g = [System.Drawing.Graphics]::FromImage($bmp)
		$g.InterpolationMode = 'HighQualityBicubic'
		$g.DrawImage($img, (New-Object System.Drawing.Rectangle 0, 0, $size, $size), [int](($img.Width - $side) / 2), [int](($img.Height - $side) / 2), $side, $side, 'Pixel')
		$ms = New-Object System.IO.MemoryStream
		$bmp.Save($ms, [System.Drawing.Imaging.ImageFormat]::Png)
		$g.Dispose(); $bmp.Dispose(); $img.Dispose(); $st.Dispose()
		[Convert]::ToBase64String($ms.ToArray())
	} catch { '' }
}
while ($true) {
	if ($read.IsCompleted) {
		$cmd = $read.Result
		if ($null -eq $cmd) { break }
		$s = Get-Session
		if ($s) {
			try {
				switch ($cmd.Trim()) {
					'play' { $null = Wait-Op ($s.TryTogglePlayPauseAsync()) ([bool]) }
					'next' { $null = Wait-Op ($s.TrySkipNextAsync()) ([bool]) }
					'prev' { $null = Wait-Op ($s.TrySkipPreviousAsync()) ([bool]) }
				}
			} catch { }
		}
		$read = $in.ReadLineAsync()
		$lastAt = [DateTime]::MinValue
	}
	try {
		$s = Get-Session
		if ($s) {
			$p = Wait-Op ($s.TryGetMediaPropertiesAsync()) $propsType
			$pb = $s.GetPlaybackInfo()
			$tl = $s.GetTimelineProperties()
			$key = "$($p.Title)|$($p.Artist)"
			$o = [ordered]@{ t = "$($p.Title)"; a = "$($p.Artist)"; app = "$($s.SourceAppUserModelId)"; on = ($pb.PlaybackStatus -eq 'Playing');
				pos = [int]$tl.Position.TotalSeconds; len = [int]$tl.EndTime.TotalSeconds; at = [DateTimeOffset]$tl.LastUpdatedTime | ForEach-Object { $_.ToUnixTimeMilliseconds() } }
			if ($key -ne $artFor) { $o.art = Get-Art $p; $artFor = $key }
		} else { $o = [ordered]@{ t = '' } }
		$line = $o | ConvertTo-Json -Compress
		$same = ($line -replace '"art":"[^"]*",?', '') -eq $last
		if (-not $same -or ([DateTime]::Now - $lastAt).TotalSeconds -ge 5) {
			[Console]::Out.WriteLine($line); [Console]::Out.Flush()
			$last = ($line -replace '"art":"[^"]*",?', ''); $lastAt = [DateTime]::Now
		}
	} catch { }
	Start-Sleep -Milliseconds 700
}
