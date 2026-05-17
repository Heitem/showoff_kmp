# Removes the showoff:// URL scheme registration created by register-protocol.ps1.

$root = "HKCU:\Software\Classes\showoff"
if (Test-Path $root) {
    Remove-Item -Path $root -Recurse -Force
    Write-Host "Removed $root"
} else {
    Write-Host "Nothing to remove."
}
