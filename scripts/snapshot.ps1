# Code snapshot helper: back up the project before a risky change, restore later if needed.
# (ASCII only on purpose: Windows PowerShell 5.1 misreads UTF-8 scripts without BOM.)
#
# Usage:
#   .\scripts\snapshot.ps1                      -> zip the current code into ..\backups\
#   .\scripts\snapshot.ps1 -Label before-fix    -> same, with a label in the file name
#   .\scripts\snapshot.ps1 -List                -> list existing snapshots
#   .\scripts\snapshot.ps1 -Restore <zip>       -> restore one (current code is snapshotted first)
#
# Snapshots exclude build output and local-only files, so they stay a few hundred KB.
# If the project has .git, prefer git for history: this script is the safety net for "I edited
# 20 files and something broke" moments, not a replacement for commits.
param(
    [string]$Label = "",
    [string]$Restore = "",
    [switch]$List
)

$ErrorActionPreference = "Stop"

$project = Resolve-Path (Join-Path $PSScriptRoot "..")
$project = $project.Path.TrimEnd('\')
$name = Split-Path $project -Leaf
$backupDir = Join-Path (Split-Path $project) "backups"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

$excludeDirs = @("build", ".gradle", ".toolchain", ".idea", ".kotlin", ".git")
$excludeFiles = @("local.properties")

function New-Snapshot([string]$suffix) {
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $safe = if ($suffix) { "-" + ($suffix -replace '[^\w\-]', '_') } else { "" }
    $zip = Join-Path $backupDir "$name-$stamp$safe.zip"

    $stage = Join-Path ([System.IO.Path]::GetTempPath()) "snap-$stamp"
    if (Test-Path $stage) { Remove-Item $stage -Recurse -Force }
    $dest = Join-Path $stage $name
    New-Item -ItemType Directory -Force -Path $dest | Out-Null

    $robo = @($project, $dest, "/E", "/NFL", "/NDL", "/NJH", "/NJS", "/NP", "/XD") + $excludeDirs + @("/XF") + $excludeFiles
    $null = robocopy @robo
    if ($LASTEXITCODE -ge 8) { throw "robocopy failed with code $LASTEXITCODE" }

    Compress-Archive -Path $dest -DestinationPath $zip -Force
    Remove-Item $stage -Recurse -Force -ErrorAction SilentlyContinue

    $size = [math]::Round((Get-Item $zip).Length / 1KB, 1)
    $hash = (Get-FileHash $zip -Algorithm SHA256).Hash
    Write-Host "Snapshot: $zip ($size KB)"
    Write-Host "SHA256:   $hash"
    return $zip
}

if ($List) {
    $items = Get-ChildItem $backupDir -Filter "*.zip" | Sort-Object LastWriteTime -Descending
    if (-not $items) { Write-Host "No snapshots in $backupDir"; exit 0 }
    $items | ForEach-Object {
        "{0}  {1,8:N1} KB  {2}" -f $_.Name, ($_.Length / 1KB), $_.LastWriteTime.ToString("yyyy-MM-dd HH:mm")
    }
    exit 0
}

if ($Restore) {
    $zip = (Resolve-Path $Restore).Path
    if (-not (Test-Path $zip)) { throw "Snapshot not found: $Restore" }

    Write-Host "Restoring $zip into $project"
    Write-Host "The current code is snapshotted first, so this is reversible."
    $safety = New-Snapshot "before-restore"

    $tmp = Join-Path ([System.IO.Path]::GetTempPath()) ("restore-" + (Get-Date -Format "yyyyMMddHHmmss"))
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive $zip $tmp -Force
    $inner = Get-ChildItem $tmp -Directory | Select-Object -First 1
    $source = if ($inner -and (Test-Path (Join-Path $inner.FullName "settings.gradle.kts"))) { $inner.FullName } else { $tmp }

    # Mirrors the snapshot back over the project. No /MIR, so extra files (build output,
    # local.properties) are left alone; build output is not in the snapshot anyway.
    $robo = @($source, $project, "/E", "/IS", "/IT", "/NFL", "/NDL", "/NJH", "/NJS", "/NP")
    $null = robocopy @robo
    if ($LASTEXITCODE -ge 8) { throw "robocopy failed with code $LASTEXITCODE" }
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue

    Write-Host "Restored."
    Write-Host "Undo snapshot (the code as it was right before this restore): $safety"
    Write-Host "Rebuild with scripts\build.ps1, or open the project in Android Studio."
    exit 0
}

New-Snapshot $Label
