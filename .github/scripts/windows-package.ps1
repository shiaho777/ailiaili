$ErrorActionPreference = 'Stop'
$version = (Get-Content gradle.properties | ConvertFrom-StringData).appVersion
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid appVersion' }
$base = Join-Path $PWD 'desktopApp/build/compose/binaries/main'
$image = Join-Path $base 'app/ailiaili'
$out = New-Item -ItemType Directory -Path 'build/windows-x64' -Force
$stem = Join-Path $out "ailiaili-$version-windows-x64"
$installer = "$stem.msi"
$archive = "$stem.zip"
$test = Join-Path $env:RUNNER_TEMP 'Windows playback'
New-Item -ItemType Directory -Path $test -Force | Out-Null
$env:JAVA_TOOL_OPTIONS = '-Dskiko.renderApi=SOFTWARE'

function Test-AppWindow([string]$folder) {
    foreach ($part in 'ailiaili.exe', 'runtime/bin/server/jvm.dll', 'app/resources/vlc/libvlc.dll', 'app/resources/vlc/plugins/codec/libavcodec_plugin.dll') {
        if (!(Test-Path (Join-Path $folder $part))) { throw "Missing $part in $folder" }
    }
    $process = Start-Process -FilePath (Join-Path $folder 'ailiaili.exe') -PassThru
    try {
        for ($i = 0; $i -lt 60; $i++) {
            Start-Sleep -Seconds 1
            $process.Refresh()
            if ($process.HasExited) { throw "App exited with code $($process.ExitCode)" }
            if ($process.MainWindowTitle -eq 'ailiaili' -and $process.Responding) {
                Start-Sleep -Seconds 4
                $process.Refresh()
                if (!$process.HasExited -and $process.Responding) {
                    Write-Host "Window ready in $folder"
                    return
                }
            }
        }
        throw "App window did not appear in $folder"
    } finally {
        if (!$process.HasExited) {
            $process.CloseMainWindow() | Out-Null
            if (!$process.WaitForExit(10000)) { $process.Kill(); $process.WaitForExit() }
        }
    }
}

Copy-Item "$base/msi/ailiaili-$version.msi" $installer
[IO.Compression.ZipFile]::CreateFromDirectory($image, $archive, [IO.Compression.CompressionLevel]::Optimal, $true)
[IO.Compression.ZipFile]::ExtractToDirectory($archive, $test)
$portable = Join-Path $test 'ailiaili'
Test-AppWindow $portable
$app = Join-Path $portable 'app'
javac -proc:none -cp "$app/*" -d $test .github/scripts/WindowsPlayback.java
if ($LASTEXITCODE -ne 0) { throw 'Playback test compilation failed' }
java "-Dskiko.library.path=$app" "-Dcompose.application.resources.dir=$app/resources" -cp "$test;$app/*" WindowsPlayback
if ($LASTEXITCODE -ne 0) { throw 'Playback test failed' }

function Invoke-Installer([string]$operation) {
    $process = Start-Process msiexec.exe -ArgumentList "$operation `"$installer`" /qn /norestart" -Wait -PassThru
    if ($process.ExitCode -ne 0) { throw "MSI $operation failed with code $($process.ExitCode)" }
}

Invoke-Installer '/i'
try {
    $folder = @("$env:LOCALAPPDATA/ailiaili", "$env:LOCALAPPDATA/Programs/ailiaili", "$env:ProgramFiles/ailiaili") |
        Where-Object { Test-Path "$_/ailiaili.exe" } | Select-Object -First 1
    if (!$folder) { throw 'Installed launcher not found' }
    Test-AppWindow $folder
} finally {
    Invoke-Installer '/x'
}
if (Test-Path "$folder/ailiaili.exe") { throw 'Uninstall did not remove launcher' }
Get-FileHash $installer, $archive -Algorithm SHA256 | ForEach-Object {
    "$($_.Hash.ToLowerInvariant())  $(Split-Path $_.Path -Leaf)"
} | Set-Content -Encoding ascii (Join-Path $out 'SHA256SUMS')
