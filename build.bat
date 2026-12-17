@echo off
setlocal
set "ROOT=%~dp0"
set "BUILD_DIR=%ROOT%build\classes"

if not exist "%BUILD_DIR%" mkdir "%BUILD_DIR%"

javac -encoding UTF-8 -d "%BUILD_DIR%" "%ROOT%keintest.java"
if errorlevel 1 exit /b 1

copy /Y "%ROOT%moe_common_4808_frequency.csv" "%BUILD_DIR%\moe_common_4808_frequency.csv" >nul
if errorlevel 1 exit /b 1

jar --create --file "%ROOT%build\keintest.jar" --main-class keintest -C "%BUILD_DIR%" .
if errorlevel 1 exit /b 1

echo Built %ROOT%build\keintest.jar
