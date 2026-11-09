@echo off
setlocal
cd /d "%~dp0"
set "DIST=%TEMP%\ChessStepGradle\gradle-8.9"
if not exist "%DIST%\bin\gradle.bat" (
    echo Downloading Gradle 8.9 ^(first run only^)...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $path=Join-Path $env:TEMP 'ChessStepGradle'; New-Item -Force -ItemType Directory $path | Out-Null; Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile (Join-Path $path 'gradle.zip'); Expand-Archive -Path (Join-Path $path 'gradle.zip') -DestinationPath $path -Force"
    if errorlevel 1 goto :failed
)
where py >nul 2>&1
if errorlevel 1 (
    python tools\prepare_stockfish.py
) else (
    py -3 tools\prepare_stockfish.py
)
if errorlevel 1 goto :failed
call "%DIST%\bin\gradle.bat" :app:assembleDebug
if errorlevel 1 goto :failed
echo.
echo READY: app\build\outputs\apk\debug\app-debug.apk
pause
exit /b 0
:failed
echo.
echo BUILD FAILED. Check Android Studio SDK, internet connection and Python 3.
pause
exit /b 1
