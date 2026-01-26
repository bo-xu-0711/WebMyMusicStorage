@echo off
echo Starting MyMusic Web Application...
echo.

REM Check if Java is installed
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo Error: Java is not installed or not in PATH
    pause
    exit /b 1
)

REM Check if Maven is installed
mvn -version >nul 2>&1
if %errorlevel% neq 0 (
    echo Error: Maven is not installed or not in PATH
    pause
    exit /b 1
)

echo Building and running the application...
echo Using local profile for development...
echo.

REM Build and run the application with the local profile
call mvn clean spring-boot:run -Plocal

echo.
echo Application stopped.
pause