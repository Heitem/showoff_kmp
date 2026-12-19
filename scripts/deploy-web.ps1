# Build the Wasm web distribution and copy it to the server's staging dir.
Set-Location (Split-Path -Parent $PSScriptRoot)
.\gradlew.bat :composeApp:wasmJsBrowserDistribution
scp -r composeApp\build\dist\wasmJs\productionExecutable pi:/tmp/showoff-web
