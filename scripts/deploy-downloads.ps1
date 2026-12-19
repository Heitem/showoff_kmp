<#
.SYNOPSIS
    Build the Windows-side ShowOff artifacts (desktop .msi + signed .apk) and
    deploy them to the self-hosted server's downloads folder, so the web app's
    "Get the app" buttons can serve them.

.DESCRIPTION
    jpackage cannot cross-build, so this only produces the artifacts buildable
    on Windows. Build the Linux .deb on the Linux host and the macOS .dmg on a
    Mac, drop them into this repo's downloads\ folder as ShowOff-linux.deb /
    ShowOff-macos.dmg, and they will be uploaded alongside the rest.

    Every file in downloads\ named ShowOff-* is pushed to the server. The server
    serves files live, so no restart is needed after a deploy.

.PARAMETER ServerHost
    SSH target for the server: an ~/.ssh/config alias or user@host.

.PARAMETER RemoteDir
    Absolute path to the server's downloads folder (must match downloads.path /
    DOWNLOADS_PATH on the server).

.EXAMPLE
    .\scripts\deploy-downloads.ps1
    Build MSI + APK, stage them, then upload all ShowOff-* files.

.EXAMPLE
    .\scripts\deploy-downloads.ps1 -SkipBuild
    Re-upload whatever is already staged in downloads\ without rebuilding.
#>
[CmdletBinding()]
param(
    [string]$ServerHost = "pi",
    [string]$RemoteDir  = "/home/heitem/Downloads/showoff/downloads",
    [switch]$SkipBuild,
    [switch]$SkipApk,
    [switch]$SkipMsi
)

$ErrorActionPreference = "Stop"

$RepoRoot = Split-Path -Parent $PSScriptRoot
$LocalDir = Join-Path $RepoRoot "downloads"
$Gradle   = Join-Path $RepoRoot "gradlew.bat"

if (-not (Get-Command ssh -ErrorAction SilentlyContinue)) {
    throw "ssh/scp not found. Enable the Windows OpenSSH Client (Settings > Apps > Optional Features)."
}
New-Item -ItemType Directory -Force $LocalDir | Out-Null

function Invoke-Gradle([string[]]$GradleArgs) {
    Write-Host "> gradlew $($GradleArgs -join ' ')" -ForegroundColor Cyan
    & $Gradle @GradleArgs --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed: $($GradleArgs -join ' ')" }
}

function Copy-Artifact([string]$SearchDir, [string]$Pattern, [string]$CanonicalName) {
    $art = Get-ChildItem $SearchDir -Filter $Pattern -Recurse -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $art) { throw "Build artifact not found ($Pattern under $SearchDir). Did the build run?" }
    Copy-Item $art.FullName (Join-Path $LocalDir $CanonicalName) -Force
    Write-Host ("  staged {0}  ({1:N1} MB)" -f $CanonicalName, ($art.Length / 1MB))
}

# 1. Build + stage the Windows-side artifacts.
if (-not $SkipBuild) {
    $tasks = @()
    if (-not $SkipMsi) { $tasks += ":composeApp:packageMsi" }
    if (-not $SkipApk) { $tasks += ":androidApp:assembleRelease" }
    if ($tasks.Count -gt 0) { Invoke-Gradle $tasks }
}
if (-not $SkipMsi) {
    Copy-Artifact "$RepoRoot\composeApp\build\compose\binaries\main\msi" "*.msi" "ShowOff-windows.msi"
}
if (-not $SkipApk) {
    Copy-Artifact "$RepoRoot\androidApp\build\outputs\apk\release" "*.apk" "ShowOff-android.apk"
}

# 2. Collect everything staged for download (incl. any .dmg/.deb dropped in).
$files = Get-ChildItem $LocalDir -File | Where-Object { $_.Name -like "ShowOff-*" }
if (-not $files) { Write-Host "Nothing named ShowOff-* in $LocalDir to deploy."; return }

# 3. Push to the server. The /downloads route reads the folder live -> no restart.
Write-Host "Ensuring $RemoteDir on $ServerHost ..." -ForegroundColor Cyan
& ssh $ServerHost "mkdir -p '$RemoteDir'"
if ($LASTEXITCODE -ne 0) { throw "ssh mkdir failed - check connectivity/credentials for $ServerHost." }

foreach ($f in $files) {
    Write-Host ("Uploading {0} ({1:N1} MB) ..." -f $f.Name, ($f.Length / 1MB)) -ForegroundColor Cyan
    & scp $f.FullName "${ServerHost}:$RemoteDir/$($f.Name)"
    if ($LASTEXITCODE -ne 0) { throw "scp failed for $($f.Name)." }
}

Write-Host ""
Write-Host "Deployed to ${ServerHost}:$RemoteDir" -ForegroundColor Green
$files | ForEach-Object { Write-Host "  $($_.Name)" }
Write-Host "Done - no server restart needed."
