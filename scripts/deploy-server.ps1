# Build the server fat JAR and copy it to the server's ShowOff folder.
Set-Location (Split-Path -Parent $PSScriptRoot)
.\gradlew.bat :server:buildFatJar
scp server\build\libs\imdb-scraper.jar heitem@192.168.11.111:~/Downloads/showoff/
