# Builds an installable .xpi from browserExtension/firefox.
#
# An .xpi is a plain ZIP whose manifest.json sits at the archive ROOT, with
# forward-slash path separators. This script writes entries via .NET ZipArchive
# (NOT Compress-Archive, which emits backslash paths in Windows PowerShell 5.1
# and makes Firefox fail to find icons/popup files).
#
# Usage (PowerShell, from anywhere):
#   .\build-xpi.ps1
#   .\build-xpi.ps1 -OutFile "C:\tmp\showoff.xpi"
#
# NOTE: the resulting .xpi is UNSIGNED. Stable Firefox will refuse it
# ("addon is corrupt or invalid"). Use it via about:debugging -> Load
# Temporary Add-on, OR sign it with `web-ext sign` for permanent install.

param(
    [string]$Source = "$PSScriptRoot\firefox",
    [string]$OutFile = "$PSScriptRoot\dist\showoff-imdb.xpi"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath (Join-Path $Source "manifest.json"))) {
    throw "No manifest.json under $Source - is the path right?"
}

# Top-level files/folders to leave OUT of the package.
$exclude = @("README.md", "install", "dist")

$srcFull = (Resolve-Path -LiteralPath $Source).Path

$outDir = Split-Path -Parent $OutFile
if ($outDir -and -not (Test-Path -LiteralPath $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}
if (Test-Path -LiteralPath $OutFile) { Remove-Item -LiteralPath $OutFile -Force }

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$files = Get-ChildItem -LiteralPath $Source -Recurse -File -Force | Where-Object {
    $rel = $_.FullName.Substring($srcFull.Length).TrimStart('\', '/')
    $top = ($rel -split '[\\/]')[0]
    $exclude -notcontains $top
}

$fs = [System.IO.File]::Create($OutFile)
try {
    $zip = New-Object System.IO.Compression.ZipArchive($fs, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($f in $files) {
            # Relative path with forward slashes, as required by the ZIP/XPI format.
            $entryName = $f.FullName.Substring($srcFull.Length).TrimStart('\', '/').Replace('\', '/')
            $entry = $zip.CreateEntry($entryName, [System.IO.Compression.CompressionLevel]::Optimal)
            $in = [System.IO.File]::OpenRead($f.FullName)
            $out = $entry.Open()
            try { $in.CopyTo($out) } finally { $out.Dispose(); $in.Dispose() }
        }
    }
    finally { $zip.Dispose() }
}
finally { $fs.Dispose() }

$size = [math]::Round((Get-Item -LiteralPath $OutFile).Length / 1KB, 1)
Write-Host "Built $OutFile ($size KB)"
Write-Host "Install: about:debugging -> Load Temporary Add-on -> pick this file."
