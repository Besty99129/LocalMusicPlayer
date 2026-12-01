# Publishes a new version: bumps the version, commits, tags and pushes.
# GitHub Actions then builds the signed APK and attaches it to a GitHub Release.
#
# Usage:
#   .\scripts\release.ps1 0.4.0 "Release notes, one line"
#   .\scripts\release.ps1 0.4.0 -NotesFile notes.md     (multi-line notes, UTF-8 file)
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string]$Notes = "",
    [string]$NotesFile = ""
)
$ErrorActionPreference = "Stop"
$project = Resolve-Path (Join-Path $PSScriptRoot "..")
Push-Location $project
try {
    if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "Version must look like 1.2.3" }
    if (git status --porcelain) { throw "Working tree has uncommitted changes. Commit them first." }

    $propsPath = Join-Path $project "gradle.properties"
    $props = [IO.File]::ReadAllText($propsPath)
    $code = [int]([regex]::Match($props, 'app\.versionCode=(\d+)').Groups[1].Value) + 1
    $props = [regex]::Replace($props, 'app\.versionName=.*', "app.versionName=$Version")
    $props = [regex]::Replace($props, 'app\.versionCode=\d+', "app.versionCode=$code")
    [IO.File]::WriteAllText($propsPath, $props, (New-Object Text.UTF8Encoding $false))

    $notesPath = Join-Path $env:TEMP "localmusic-release-notes.txt"
    if ($NotesFile) {
        Copy-Item $NotesFile $notesPath -Force
    } else {
        if (-not $Notes) { $Notes = "v$Version" }
        [IO.File]::WriteAllText($notesPath, $Notes, (New-Object Text.UTF8Encoding $false))
    }

    git add gradle.properties
    git commit -m "Release v$Version"
    git tag -a "v$Version" -F $notesPath
    git push
    git push origin "v$Version"
    Write-Host "Pushed v$Version (versionCode $code). GitHub Actions is building the APK now."
} finally {
    Pop-Location
}
