@echo off
setlocal
call "%~dp0build.bat"
if errorlevel 1 exit /b 1

java -jar "%~dp0build\keintest.jar"
