@echo off
setlocal

if exist "C:\Program Files\Java\jdk-21.0.12\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.12"
) else if exist "C:\Program Files\Java\jdk-21\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21"
)
if defined JAVA_HOME (
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)

echo ===================================================
echo  TN Police Canteen - Stage 2 Environment Check
echo ===================================================
echo.

echo [1/4] Checking Java 21...
java -version 2>&1 | findstr /C:"21." >nul
if errorlevel 1 (
    echo [WARNING] Java 21 was not detected!
    java -version
    echo Please set JAVA_HOME to your JDK 21 folder.
) else (
    echo [OK] Java 21 detected.
    java -version
)

echo.
echo [2/4] Checking Node.js and npm...
where node >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Node.js not found. Install Node.js 22 LTS from https://nodejs.org/
    pause
    exit /b 1
) else (
    node -v
)
where npm >nul 2>&1
if errorlevel 1 (
    echo [ERROR] npm not found. Reinstall Node.js 22 LTS.
    pause
    exit /b 1
) else (
    call npm -v
)

echo.
echo [3/4] Checking MySQL service MySQL80...
sc query MySQL80 2>nul | findstr /C:"RUNNING" >nul
if errorlevel 1 (
    echo [WARNING] Service MySQL80 is not running or not found.
    echo Start it from Windows Services - services.msc - or run: net start MySQL80
) else (
    echo [OK] MySQL80 is running.
)

echo.
echo [4/4] Checking local config file...
if not exist "%~dp0backend\src\main\resources\application-local.yml" (
    copy "%~dp0backend\src\main\resources\application-local.yml.example" "%~dp0backend\src\main\resources\application-local.yml" >nul
    echo [ACTION NEEDED] Created backend\src\main\resources\application-local.yml
    echo Open it in Notepad or IntelliJ and enter your MySQL root password!
) else (
    echo [OK] application-local.yml already exists.
)

echo.
echo Installing frontend dependencies...
cd /d "%~dp0frontend"
call npm install
if errorlevel 1 (
    echo [ERROR] npm install failed. Check your internet connection or error message above.
    cd /d "%~dp0"
    pause
    exit /b 1
)
cd /d "%~dp0"

echo.
echo Setup check complete!
pause
