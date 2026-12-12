# 改代码 -> 编译 -> 直接装到连着 USB 的手机 -> 启动。改小 bug 时最快的一条路（不用等 CI）。
# 用法：
#   powershell -ExecutionPolicy Bypass -File scripts\run.ps1            # debug 包，覆盖安装并启动
#   powershell -ExecutionPolicy Bypass -File scripts\run.ps1 -Release   # release 包（体积小、和正式版一致）
param(
    [switch]$Release
)

$ErrorActionPreference = "Stop"

$project = Resolve-Path (Join-Path $PSScriptRoot "..")
$tc = Join-Path (Split-Path $project) ".toolchain"
$adb = Join-Path $tc "android-sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) {
    throw "adb not found. Run scripts\setup-toolchain.ps1 first."
}

$task = if ($Release) { "assembleRelease" } else { "assembleDebug" }
& (Join-Path $PSScriptRoot "build.ps1") $task
if ($LASTEXITCODE -ne 0) { throw "build failed" }

$apkRel = if ($Release) {
    "app\build\outputs\apk\release\app-release.apk"
} else {
    "app\build\outputs\apk\debug\app-debug.apk"
}
$apk = Join-Path $project $apkRel
if (-not (Test-Path $apk)) { throw "apk not found: $apk" }

$devices = & $adb devices | Select-String -Pattern "\tdevice$"
if (-not $devices) { throw "no device connected. Enable USB debugging and run 'adb devices'." }

Write-Host "Installing $apkRel ..."
& $adb install -r $apk
if ($LASTEXITCODE -ne 0) {
    Write-Host "install failed; if it is a signature conflict, uninstall once: adb uninstall com.example.music"
    exit $LASTEXITCODE
}

& $adb shell am start -n "com.example.music/com.example.music.app.MainActivity"
Write-Host "Done."
