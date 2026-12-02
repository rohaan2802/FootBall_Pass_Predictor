@echo off
setlocal
cd /d "%~dp0.."
call scripts\build.bat || exit /b %errorlevel%
javac -encoding UTF-8 -cp "build" -d "build" "src\test\java\sports\PredictorTests.java" || exit /b 1
java -ea -cp build sports.PredictorTests
