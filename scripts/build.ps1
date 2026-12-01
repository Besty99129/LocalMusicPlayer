# Builds the app with the portable toolchain in <workspace>\.toolchain.
# Usage:  .\scripts\build.ps1                 -> debug APK
#         .\scripts\build.ps1 assembleRelease -> release APK
#         .\scripts\build.ps1 <any gradle task(s)>
$ErrorActionPreference = "Stop"

$project = Resolve-Path (Join-Path $PSScriptRoot "..")
$tc = Join-Path (Split-Path $project) ".toolchain"
if (-not (Test-Path "$tc\jdk-17\bin\java.exe")) {
    throw "Toolchain not found. Run scripts\setup-toolchain.ps1 first."
}

$env:JAVA_HOME = Join-Path $tc "jdk-17"
$env:ANDROID_HOME = Join-Path $tc "android-sdk"
$env:GRADLE_USER_HOME = Join-Path $tc "gradle-home"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# local.properties tells Gradle where the SDK is (forward slashes are safest)
$sdkPath = $env:ANDROID_HOME.Replace('\', '/')
Set-Content -Path (Join-Path $project "local.properties") -Value "sdk.dir=$sdkPath" -Encoding ASCII

if (-not (Test-Path (Join-Path $project "gradlew.bat"))) {
    & (Join-Path $tc "gradle-8.11.1\bin\gradle.bat") -p $project wrapper --gradle-version 8.11.1
}

$tasks = @("assembleDebug")
if ($args.Count -gt 0) { $tasks = @($args) }
Push-Location $project
try {
    & .\gradlew.bat @tasks --console=plain
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
