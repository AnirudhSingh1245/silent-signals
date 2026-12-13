$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $projectRoot

Write-Host "Building Silent Signals..." -ForegroundColor Cyan
mvn --batch-mode --no-transfer-progress clean package
if ($LASTEXITCODE -ne 0) { throw "Maven packaging failed." }

if (-not $env:JAVA_HOME) { throw "JAVA_HOME is not set. Configure a 64-bit JDK 21." }
$jpackage = Join-Path $env:JAVA_HOME "bin\jpackage.exe"
$jmods = Join-Path $env:JAVA_HOME "jmods"
if (-not (Test-Path $jpackage)) { throw "jpackage.exe was not found: $jpackage" }
if (-not (Test-Path $jmods)) { throw "JDK jmods directory was not found: $jmods" }

$targetDir = Join-Path $projectRoot "target"
$stagingRoot = Join-Path $projectRoot "dist"
$inputDir = Join-Path $stagingRoot "jpackage-input"
$libsDir = Join-Path $inputDir "libs"
$javafxModulesDir = Join-Path $targetDir "javafx-modules"
$appImageDir = Join-Path $stagingRoot "SilentSignals"
$jarPath = Join-Path $targetDir "silent-signals-1.0-SNAPSHOT.jar"
$sqliteJar = Join-Path $targetDir "libs\sqlite-jdbc-3.46.1.3.jar"

if (-not (Test-Path $jarPath)) { throw "Application JAR not found: $jarPath" }
if (-not (Test-Path $sqliteJar)) { throw "SQLite JDBC runtime dependency not found: $sqliteJar" }

$javafxJarNames = @(
    "javafx-base-21.0.5-win.jar",
    "javafx-graphics-21.0.5-win.jar",
    "javafx-controls-21.0.5-win.jar",
    "javafx-fxml-21.0.5-win.jar"
)
foreach ($name in $javafxJarNames) {
    if (-not (Test-Path (Join-Path $targetDir "libs\$name"))) {
        throw "Required Windows JavaFX module not found: $name"
    }
}

if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
if (Test-Path $javafxModulesDir) { Remove-Item $javafxModulesDir -Recurse -Force }
if (Test-Path $appImageDir) { Remove-Item $appImageDir -Recurse -Force }
New-Item -ItemType Directory -Path $libsDir -Force | Out-Null
New-Item -ItemType Directory -Path $javafxModulesDir -Force | Out-Null

Copy-Item $jarPath (Join-Path $inputDir "SilentSignals.jar")
Copy-Item $sqliteJar $libsDir
foreach ($name in $javafxJarNames) {
    Copy-Item (Join-Path $targetDir "libs\$name") $javafxModulesDir
}

Write-Host "Creating self-contained Windows application image..." -ForegroundColor Cyan
$jpackageArgs = @(
    "--type", "app-image",
    "--name", "SilentSignals",
    "--app-version", "1.1.0",
    "--vendor", "Anirudh Singh",
    "--input", $inputDir,
    "--dest", $stagingRoot,
    "--main-jar", "SilentSignals.jar",
    "--main-class", "com.silentsignals.App",
    "--class-path", "libs/sqlite-jdbc-3.46.1.3.jar",
    "--module-path", "$jmods;$javafxModulesDir",
    "--add-modules", "javafx.controls,javafx.fxml,java.sql,java.logging"
)
& $jpackage @jpackageArgs
if ($LASTEXITCODE -ne 0) { throw "jpackage failed to create the Windows application image." }

$exePath = Join-Path $appImageDir "SilentSignals.exe"
if (-not (Test-Path $exePath)) { throw "Expected application launcher was not created: $exePath" }
if (-not (Test-Path (Join-Path $appImageDir "runtime"))) { throw "Bundled Java runtime was not created." }

$readme = @'
Silent Signals 1.1.0 - Windows application

1. Extract the complete ZIP folder.
2. Double-click SilentSignals.exe to launch the application.

The package includes its own Java runtime. Java does not need to be installed separately.
Keep the app, app folder, and runtime folder together.

Your local database is stored under %LOCALAPPDATA%\SilentSignals.
Monitoring is opt-in and activity data stays on this computer.
'@
Set-Content -Path (Join-Path $appImageDir "README-WINDOWS.txt") -Value $readme -Encoding UTF8

$zipPath = Join-Path $stagingRoot "SilentSignals-Windows.zip"
if (Test-Path $zipPath) { Remove-Item $zipPath -Force }
Compress-Archive -Path (Join-Path $appImageDir "*") -DestinationPath $zipPath -CompressionLevel Optimal

Write-Host ""
Write-Host "Self-contained Windows EXE package created:" -ForegroundColor Green
Write-Host $zipPath
Write-Host "Launcher: $exePath"
Write-Host "The package includes a bundled Java runtime and does not require a separate Java installation."
