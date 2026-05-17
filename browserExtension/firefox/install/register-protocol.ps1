# Registers the `showoff://` URL scheme with the current user on Windows,
# so that clicks in the Firefox extension (and any browser) open the desktop
# ShowOff app with the IMDb id appended as a CLI argument.
#
# Usage (PowerShell, run as current user — no admin needed):
#   .\register-protocol.ps1 -ExePath "C:\path\to\ShowOff\ShowOff.exe"
#
# To unregister later:
#   .\unregister-protocol.ps1
#
# After registration, clicking "Add to ShowOff" in the extension will spawn:
#   "C:\path\to\ShowOff\ShowOff.exe" "showoff://add?imdb=tt1375666"
# which Main.kt parses and forwards to the Compose Add dialog.

param(
    [Parameter(Mandatory = $true)]
    [string]$ExePath
)

$resolved = Resolve-Path -LiteralPath $ExePath -ErrorAction Stop
$exe = $resolved.Path
if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) {
    throw "ExePath '$exe' does not point to a file."
}

$root = "HKCU:\Software\Classes\showoff"
$cmd  = "$root\shell\open\command"

New-Item -Path $root -Force | Out-Null
Set-ItemProperty -Path $root -Name "(default)" -Value "URL:ShowOff Protocol"
Set-ItemProperty -Path $root -Name "URL Protocol" -Value ""

New-Item -Path "$root\DefaultIcon" -Force | Out-Null
Set-ItemProperty -Path "$root\DefaultIcon" -Name "(default)" -Value "`"$exe`",1"

New-Item -Path $cmd -Force | Out-Null
Set-ItemProperty -Path $cmd -Name "(default)" -Value "`"$exe`" `"%1`""

Write-Host "Registered showoff:// to launch $exe"
Write-Host "Test it with:  start showoff://add?imdb=tt1375666"
