@echo off
setlocal
cd /d "%~dp0.."
call scripts\build.bat || exit /b %errorlevel%
java -cp build sports.MainPassPredictor %*
