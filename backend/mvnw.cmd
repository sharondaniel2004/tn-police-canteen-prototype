@echo off
setlocal EnableDelayedExpansion
set "BASE_DIR=%~dp0"
set "PROPS=%BASE_DIR%.mvn\wrapper\maven-wrapper.properties"

for /f "usebackq tokens=1,* delims==" %%A in ("%PROPS%") do (
    if "%%A"=="distributionUrl" set "MVN_URL=%%B"
)

set "MVN_VERSION=3.9.9"
set "CACHE_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MVN_VERSION%"
set "MVN_BIN=%CACHE_DIR%\apache-maven-%MVN_VERSION%\bin\mvn.cmd"

if not exist "%MVN_BIN%" (
    echo Downloading Apache Maven %MVN_VERSION%...
    if not exist "%CACHE_DIR%" mkdir "%CACHE_DIR%"
    set "ZIP_FILE=%CACHE_DIR%\apache-maven-%MVN_VERSION%-bin.zip"
    powershell -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%MVN_URL%' -OutFile '!ZIP_FILE!'"
    if errorlevel 1 (
        echo ERROR: Could not download Maven. Check your internet connection.
        exit /b 1
    )
    powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '!ZIP_FILE!' -DestinationPath '%CACHE_DIR%' -Force"
    del "!ZIP_FILE!" >nul 2>&1
)

call "%MVN_BIN%" %*
exit /b %ERRORLEVEL%
