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

echo Starting TN Police Canteen - Stage 2...

if not exist "%~dp0backend\src\main\resources\application-local.yml" (
    echo [ERROR] Missing backend\src\main\resources\application-local.yml
    echo Run setup.bat first, then add your MySQL password.
    pause
    exit /b 1
)

start "Canteen Backend" /D "%~dp0backend" cmd /k "mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo,local"
start "Canteen Frontend" /D "%~dp0frontend" cmd /k "npm run dev"

echo.
echo Backend starting on: http://localhost:8080
echo Frontend starting on: http://localhost:5173
echo Keep both terminal windows open while testing.
pause
