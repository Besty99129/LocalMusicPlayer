# Downloads a portable Android build toolchain (JDK 17 + Android SDK + Gradle) into <workspace>\.toolchain
# Does not touch system environment variables; scripts\build.ps1 sets them per build.
# (ASCII only on purpose: Windows PowerShell 5.1 misreads UTF-8 scripts without BOM.)
#
# Domestic mirrors first, official URLs as fallback - no VPN needed on a Chinese network.
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"

$root = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$tc = Join-Path $root ".toolchain"
$dl = Join-Path $tc "downloads"
New-Item -ItemType Directory -Force -Path $dl | Out-Null

# Tries each URL in order; the first successful download wins.
function Get-File($urls, $out) {
    if (Test-Path $out) { Write-Host "Exists: $out"; return }
    foreach ($url in $urls) {
        Write-Host "Downloading: $url"
        curl.exe -L --fail --retry 2 --connect-timeout 20 -s -S -o "$out.part" $url
        if ($LASTEXITCODE -eq 0 -and (Test-Path "$out.part")) {
            Move-Item "$out.part" $out -Force
            return
        }
        Remove-Item "$out.part" -ErrorAction SilentlyContinue
        Write-Host "  failed, trying next mirror"
    }
    throw "Download failed: $($urls -join ' | ')"
}

# 1. JDK 17 (Huawei mirror first: fast in China, same OpenJDK 17 GA build)
$jdkDir = Join-Path $tc "jdk-17"
if (-not (Test-Path "$jdkDir\bin\java.exe")) {
    $zip = Join-Path $dl "jdk17.zip"
    Get-File @(
        "https://mirrors.huaweicloud.com/openjdk/17.0.2/openjdk-17.0.2_windows-x64_bin.zip",
        "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse"
    ) $zip
    $tmp = Join-Path $tc "jdk-tmp"
    Expand-Archive $zip $tmp -Force
    Move-Item (Get-ChildItem $tmp | Select-Object -First 1).FullName $jdkDir
    Remove-Item $tmp -Recurse -Force
}
$env:JAVA_HOME = $jdkDir

# 2. Android SDK (Tencent mirror of dl.google.com)
$sdk = Join-Path $tc "android-sdk"
$cmdline = Join-Path $sdk "cmdline-tools\latest"
if (-not (Test-Path "$cmdline\bin\sdkmanager.bat")) {
    $zip = Join-Path $dl "cmdline-tools.zip"
    Get-File @(
        "https://mirrors.cloud.tencent.com/AndroidSDK/commandlinetools-win-11076708_latest.zip",
        "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
    ) $zip
    $tmp = Join-Path $sdk "cmdline-tmp"
    Expand-Archive $zip $tmp -Force
    New-Item -ItemType Directory -Force -Path (Split-Path $cmdline) | Out-Null
    Move-Item (Join-Path $tmp "cmdline-tools") $cmdline
    Remove-Item $tmp -Recurse -Force
}

$sdkmanager = Join-Path $cmdline "bin\sdkmanager.bat"
$sdkReady = (Test-Path "$sdk\platforms\android-35\android.jar") -and (Test-Path "$sdk\platform-tools\adb.exe")

if (-not $sdkReady) {
    # 2a. Preferred path: sdkmanager (needs dl.google.com to work)
    ("y`n" * 30) | & $sdkmanager --sdk_root="$sdk" --licenses | Out-Null
    & $sdkmanager --sdk_root="$sdk" "platform-tools" "platforms;android-35" "build-tools;35.0.0" | Out-Null
    $sdkReady = (Test-Path "$sdk\platforms\android-35\android.jar") -and (Test-Path "$sdk\platform-tools\adb.exe")
}

if (-not $sdkReady) {
    # 2b. Fallback: pull the official package zips straight from the Tencent mirror and unpack them.
    #     sdkmanager cannot be pointed at a mirror, so this is the only VPN-free path.
    Write-Host "sdkmanager could not fetch packages; unpacking SDK packages from the Tencent mirror instead"

    if (-not (Test-Path "$sdk\platform-tools\adb.exe")) {
        $zip = Join-Path $dl "platform-tools.zip"
        Get-File @("https://mirrors.cloud.tencent.com/AndroidSDK/platform-tools_r35.0.0-windows.zip") $zip
        Expand-Archive $zip $sdk -Force
    }

    if (-not (Test-Path "$sdk\platforms\android-35\android.jar")) {
        $zip = Join-Path $dl "platform-35.zip"
        Get-File @("https://mirrors.cloud.tencent.com/AndroidSDK/platform-35_r02.zip") $zip
        $tmp = Join-Path $tc "tmp-platform"
        Expand-Archive $zip $tmp -Force
        New-Item -ItemType Directory -Force -Path (Join-Path $sdk "platforms") | Out-Null
        Move-Item (Join-Path $tmp "android-35") (Join-Path $sdk "platforms\android-35") -Force
        Remove-Item $tmp -Recurse -Force
    }

    # The mirror has build-tools 34 (not 35). 34 is enough to build; see the note below.
    if (-not (Test-Path "$sdk\build-tools\35.0.0\aapt2.exe") -and -not (Test-Path "$sdk\build-tools\34.0.0\aapt2.exe")) {
        $zip = Join-Path $dl "build-tools-34.zip"
        Get-File @("https://mirrors.cloud.tencent.com/AndroidSDK/build-tools_r34-windows.zip") $zip
        $tmp = Join-Path $tc "tmp-buildtools"
        Expand-Archive $zip $tmp -Force
        New-Item -ItemType Directory -Force -Path (Join-Path $sdk "build-tools") | Out-Null
        Move-Item (Join-Path $tmp "android-14") (Join-Path $sdk "build-tools\34.0.0") -Force
        Remove-Item $tmp -Recurse -Force
    }

    if (-not (Test-Path "$sdk\build-tools\35.0.0\aapt2.exe")) {
        Write-Host ""
        Write-Host "NOTE: only build-tools 34.0.0 was available offline."
        Write-Host "      If Gradle complains that build-tools 35.0.0 is missing, do one of these:"
        Write-Host "      1) reach dl.google.com once (phone hotspot usually works) and rerun this script, or"
        Write-Host "      2) add this line under compileSdk in app/build.gradle.kts:  buildToolsVersion = `"34.0.0`""
        Write-Host ""
    }
}

# 3. Gradle (only used once to generate the gradle wrapper)
$gradleDir = Join-Path $tc "gradle-8.11.1"
if (-not (Test-Path "$gradleDir\bin\gradle.bat")) {
    $zip = Join-Path $dl "gradle-8.11.1-bin.zip"
    Get-File @(
        "https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-bin.zip",
        "https://services.gradle.org/distributions/gradle-8.11.1-bin.zip"
    ) $zip
    Expand-Archive $zip $tc -Force
}

Write-Host "Toolchain ready: $tc"
