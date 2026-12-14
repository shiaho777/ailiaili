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
    $exe = (Resolve-Path (Join-Path $folder 'ailiaili.exe')).ProviderPath
    $stderr = Join-Path $test 'startup.err'
    $launcher = Start-Process -FilePath $exe -RedirectStandardError $stderr -PassThru
    try {
        for ($i = 0; $i -lt 60; $i++) {
            Start-Sleep -Seconds 1
            $instances = @(Get-Process -Name ailiaili -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $exe })
            if ($i -in 2, 12, 40) {
                $instances | Select-Object Id, MainWindowTitle, Responding, MainWindowHandle | Out-Host
            }
            $window = $instances | Where-Object { $_.MainWindowTitle -eq 'ailiaili' -and $_.Responding } | Select-Object -First 1
            if ($window) {
                Start-Sleep -Seconds 4
                $window.Refresh()
                if (!$window.HasExited -and $window.Responding -and $window.MainWindowTitle -eq 'ailiaili') {
                    Write-Host "Window ready in $folder (launcher $($launcher.Id), window $($window.Id))"
                    return
                }
            }
            if ($launcher.HasExited -and !$instances.Count) { throw "App exited with code $($launcher.ExitCode)" }
        }
        throw "App window did not appear in $folder"
    } catch {
        Get-Content $stderr -Tail 30
        throw
    } finally {
        foreach ($instance in (Get-Process -Name ailiaili -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $exe })) {
            if ($instance.MainWindowHandle) { $instance.CloseMainWindow() | Out-Null }
        }
        if (!$launcher.WaitForExit(8000)) { $launcher.Kill($true); $launcher.WaitForExit() }
    }
}

Copy-Item "$base/msi/ailiaili-$version.msi" $installer
[IO.Compression.ZipFile]::CreateFromDirectory($image, $archive, [IO.Compression.CompressionLevel]::Optimal, $true)
[IO.Compression.ZipFile]::ExtractToDirectory($archive, $test)
$portable = Join-Path $test 'ailiaili'
$app = Join-Path $portable 'app'
$failures = @()
try {
    javac -proc:none -cp "$app/*" -d $test .github/scripts/WindowsPlayback.java
    if ($LASTEXITCODE -ne 0) { throw 'Playback test compilation failed' }
    java "-Dskiko.library.path=$app" "-Dcompose.application.resources.dir=$app/resources" -cp "$test;$app/*" WindowsPlayback
    if ($LASTEXITCODE -ne 0) { throw 'Playback test failed' }
} catch {
    $failures += $_.Exception.Message
}
try {
    Test-AppWindow $portable
} catch {
    $failures += $_.Exception.Message
}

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
} catch {
    $failures += $_.Exception.Message
} finally {
    Invoke-Installer '/x'
}
if (Test-Path "$folder/ailiaili.exe") { throw 'Uninstall did not remove launcher' }
if ($failures.Count) { throw ($failures -join "; ") }
Get-FileHash $installer, $archive -Algorithm SHA256 | ForEach-Object {
    "$($_.Hash.ToLowerInvariant())  $(Split-Path $_.Path -Leaf)"
} | Set-Content -Encoding ascii (Join-Path $out 'SHA256SUMS')
