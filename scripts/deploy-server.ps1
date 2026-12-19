# Build the server fat JAR and copy it to the server's ShowOff folder.
Set-Location (Split-Path -Parent $PSScriptRoot)
.\gradlew.bat :server:buildFatJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
# Upload under a temp name, then rename: the running server keeps its open jar and can still shut down cleanly.
scp server\build\libs\imdb-scraper.jar pi:~/Downloads/showoff/imdb-scraper.jar.new
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
ssh pi "mv ~/Downloads/showoff/imdb-scraper.jar.new ~/Downloads/showoff/imdb-scraper.jar"