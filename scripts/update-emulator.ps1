# Rebuild only what changed, install over the running app (keeps its data), and reopen it.
# Usage:  .\scripts\update-emulator.ps1            # Home
#         .\scripts\update-emulator.ps1 -Tab Dex   # Home, Dex, Calc, Teams or Meta
#         .\scripts\update-emulator.ps1 -Shot dex  # also save a screenshot to build\shots\dex.png
param(
    [ValidateSet('Home', 'Dex', 'Calc', 'Teams', 'Meta')] [string]$Tab = 'Home',
    [string]$Shot = ''
)
# adb and Gradle print progress on stderr; failures are checked through `$LASTEXITCODE instead.
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User') }
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$adb = Join-Path $sdk 'platform-tools\adb.exe'

& $adb get-state 1>$null 2>$null
if ($LASTEXITCODE -ne 0) { throw 'No emulator or device connected (adb get-state failed). Start the emulator first.' }

# installDebug compiles only the changed files and runs `adb install -r` for us.
# -p points Gradle at the repo, so the caller's shell keeps its own directory.
& (Join-Path $root 'gradlew.bat') -p $root installDebug --console=plain -q
if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }

& $adb shell am force-stop app.pokihelp
& $adb shell am start -n app.pokihelp/.MainActivity | Out-Null

# Bottom tab centres on a 1080-wide screen, as fractions of the width.
$x = @{ Home = 0.1; Dex = 0.3; Calc = 0.5; Teams = 0.7; Meta = 0.9 }[$Tab]
# With an override set, wm size prints the physical and the override lines; the last one is what is drawn.
$size = (& $adb shell wm size | Select-Object -Last 1) -replace '.*:\s*', ''
$w, $h = $size.Trim().Split('x') | ForEach-Object { [int]$_ }
if ($Tab -ne 'Home') {
    # Wait for the app to finish its first frame before tapping a tab.
    Start-Sleep -Seconds 4
    & $adb shell input tap ([int]($w * $x)) ([int]($h * 0.945))
}
if ($Shot) {
    Start-Sleep -Seconds 3
    $dir = Join-Path $root 'build\shots'
    New-Item -ItemType Directory -Force $dir | Out-Null
    & $adb shell screencap -p /sdcard/bitto-shot.png
    & $adb pull /sdcard/bitto-shot.png (Join-Path $dir "$Shot.png") 2>&1 | Out-Null
    Write-Output "Saved build\shots\$Shot.png"
}
Write-Output "Updated and opened $Tab."
