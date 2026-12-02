@echo off
setlocal
cd /d "%~dp0.."
if exist "build" rmdir /s /q "build"
mkdir "build"
javac -encoding UTF-8 -d "build" "src\main\java\sports\Player.java" "src\main\java\sports\Pass.java" "src\main\java\sports\MainPassPredictor.java"
if errorlevel 1 exit /b 1
echo Build complete: build\sports\MainPassPredictor.class
