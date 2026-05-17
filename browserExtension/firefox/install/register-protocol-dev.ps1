# Dev-mode variant: registers `showoff://` to launch the project via gradlew.
# Cold-launch is slow (10–30s for the Gradle build); for an everyday workflow
# package the app once and use register-protocol.ps1 against the packaged exe.
#
# Usage (PowerShell):
#   .\register-protocol-dev.ps1 -ProjectRoot "D:\Projets\ai\ShowOff_All"

param(
    [Parameter(Mandatory = $true)]
    [string]$ProjectRoot
)

$resolvedRoot = Resolve-Path -LiteralPath $ProjectRoot -ErrorAction Stop
$gradlew = Join-Path $resolvedRoot.Path "gradlew.bat"
if (-not (Test-Path -LiteralPath $gradlew -PathType Leaf)) {
    throw "Could not find gradlew.bat at $gradlew"
}

# Drop a small launcher .cmd next to gradlew that forwards %1 as --args="...".
$launcher = Join-Path $resolvedRoot.Path "browserExtension\firefox\install\showoff-launch.cmd"
@"
@echo off
cd /d "$($resolvedRoot.Path)"
call "$gradlew" :composeApp:run --args="%~1"
"@ | Set-Content -Path $launcher -Encoding ASCII

$root = "HKCU:\Software\Classes\showoff"
$cmd  = "$root\shell\open\command"

New-Item -Path $root -Force | Out-Null
Set-ItemProperty -Path $root -Name "(default)" -Value "URL:ShowOff Protocol (dev)"
Set-ItemProperty -Path $root -Name "URL Protocol" -Value ""

New-Item -Path $cmd -Force | Out-Null
Set-ItemProperty -Path $cmd -Name "(default)" -Value "`"$launcher`" `"%1`""

Write-Host "Registered showoff:// (dev) -> $launcher"
Write-Host "Test it with:  start showoff://add?imdb=tt1375666"
