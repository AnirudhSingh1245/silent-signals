$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $projectRoot

Write-Host "Building Silent Signals..." -ForegroundColor Cyan
mvn clean package
if ($LASTEXITCODE -ne 0) {
    throw "Maven packaging failed."
}

$version = "1.0.0"
$targetDir = Join-Path $projectRoot "target"
$stagingRoot = Join-Path $projectRoot "dist"
$packageName = "SilentSignals-v$version-windows"
$stagingDir = Join-Path $stagingRoot $packageName
$libsDir = Join-Path $stagingDir "libs"
$jarPath = Join-Path $targetDir "silent-signals-1.0-SNAPSHOT.jar"

if (-not (Test-Path $jarPath)) {
    throw "Application JAR not found: $jarPath"
}
if (-not (Test-Path (Join-Path $targetDir "libs"))) {
    throw "Runtime dependency folder not found. Check the Maven dependency plugin configuration."
}

if (Test-Path $stagingDir) {
    Remove-Item $stagingDir -Recurse -Force
}
New-Item -ItemType Directory -Path $libsDir -Force | Out-Null
Copy-Item $jarPath (Join-Path $stagingDir "SilentSignals.jar")
Copy-Item (Join-Path $targetDir "libs\*") $libsDir -Recurse -Force

$launcher = @'
@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
    echo Java 21 or later was not found. Install a JDK/JRE 21 and try again.
    pause
    exit /b 1
)
java --module-path "libs/javafx-base-21.0.5-win.jar;libs/javafx-graphics-21.0.5-win.jar;libs/javafx-controls-21.0.5-win.jar;libs/javafx-fxml-21.0.5-win.jar" --add-modules javafx.controls,javafx.fxml -cp "SilentSignals.jar;libs/sqlite-jdbc-3.46.1.3.jar" com.silentsignals.App
if errorlevel 1 (
    echo Silent Signals closed with an error.
    pause
)
endlocal
'@
Set-Content -Path (Join-Path $stagingDir "Run-SilentSignals.bat") -Value $launcher -Encoding ASCII

$readme = @'
Silent Signals - Windows distribution

1. Install Java 21 or later (64-bit).
2. Extract this folder to a location you can write to.
3. Double-click Run-SilentSignals.bat.

Your local database is stored under %LOCALAPPDATA%\SilentSignals.
This package includes the application and its Maven runtime dependencies.
It does not bundle a Java runtime or install anything system-wide.
'@
Set-Content -Path (Join-Path $stagingDir "README-WINDOWS.txt") -Value $readme -Encoding UTF8

$zipPath = Join-Path $stagingRoot "$packageName.zip"
if (Test-Path $zipPath) {
    Remove-Item $zipPath -Force
}
Compress-Archive -Path (Join-Path $stagingDir "*") -DestinationPath $zipPath -CompressionLevel Optimal

Write-Host ""
Write-Host "Windows package created:" -ForegroundColor Green
Write-Host $zipPath
Write-Host "This package requires Java 21 or later on the target computer."
