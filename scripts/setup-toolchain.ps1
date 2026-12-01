# Downloads a portable Android build toolchain (JDK 17 + Android SDK + Gradle) into <workspace>\.toolchain
# Does not touch system environment variables; scripts\build.ps1 sets them per build.
# (ASCII only on purpose: Windows PowerShell 5.1 misreads UTF-8 scripts without BOM.)
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"

$root = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$tc = Join-Path $root ".toolchain"
$dl = Join-Path $tc "downloads"
New-Item -ItemType Directory -Force -Path $dl | Out-Null

function Get-File($url, $out) {
    if (Test-Path $out) { Write-Host "Exists: $out"; return }
    Write-Host "Downloading: $url"
    curl.exe -L --fail --retry 3 -s -S -o "$out.part" $url
    if ($LASTEXITCODE -ne 0) { throw "Download failed: $url" }
    Move-Item "$out.part" $out
}

# 1. JDK 17
$jdkDir = Join-Path $tc "jdk-17"
if (-not (Test-Path "$jdkDir\bin\java.exe")) {
    $zip = Join-Path $dl "jdk17.zip"
    Get-File "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse" $zip
    $tmp = Join-Path $tc "jdk-tmp"
    Expand-Archive $zip $tmp -Force
    Move-Item (Get-ChildItem $tmp | Select-Object -First 1).FullName $jdkDir
    Remove-Item $tmp -Recurse -Force
}
$env:JAVA_HOME = $jdkDir

# 2. Android SDK
$sdk = Join-Path $tc "android-sdk"
$cmdline = Join-Path $sdk "cmdline-tools\latest"
if (-not (Test-Path "$cmdline\bin\sdkmanager.bat")) {
    $zip = Join-Path $dl "cmdline-tools.zip"
    Get-File "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" $zip
    $tmp = Join-Path $sdk "cmdline-tmp"
    Expand-Archive $zip $tmp -Force
    New-Item -ItemType Directory -Force -Path (Split-Path $cmdline) | Out-Null
    Move-Item (Join-Path $tmp "cmdline-tools") $cmdline
    Remove-Item $tmp -Recurse -Force
}
$sdkmanager = Join-Path $cmdline "bin\sdkmanager.bat"
("y`n" * 30) | & $sdkmanager --sdk_root="$sdk" --licenses | Out-Null
& $sdkmanager --sdk_root="$sdk" "platform-tools" "platforms;android-35" "build-tools;35.0.0" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "sdkmanager install failed" }

# 3. Gradle (only used once to generate the gradle wrapper)
$gradleDir = Join-Path $tc "gradle-8.11.1"
if (-not (Test-Path "$gradleDir\bin\gradle.bat")) {
    $zip = Join-Path $dl "gradle-8.11.1-bin.zip"
    Get-File "https://services.gradle.org/distributions/gradle-8.11.1-bin.zip" $zip
    Expand-Archive $zip $tc -Force
}

Write-Host "Toolchain ready: $tc"
