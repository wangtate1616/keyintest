@echo off
setlocal
chcp 65001 >nul
set "ROOT=%~dp0"
set "APP_VERSION=1.2.3"
set "INPUT_DIR=%ROOT%build\package-input"
set "OUTPUT_DIR=%ROOT%build\installer"
set "JPACKAGE_MSI=%OUTPUT_DIR%\中文打字練習-%APP_VERSION%.msi"
set "MSI_FILE=%OUTPUT_DIR%\ChineseTypingPractice-%APP_VERSION%.msi"

call "%ROOT%build.bat"
if errorlevel 1 exit /b 1

if not exist "%INPUT_DIR%" mkdir "%INPUT_DIR%"
copy /Y "%ROOT%build\keintest.jar" "%INPUT_DIR%\keintest.jar" >nul
if errorlevel 1 exit /b 1

if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%"
if exist "%MSI_FILE%" del /f /q "%MSI_FILE%"
if exist "%JPACKAGE_MSI%" del /f /q "%JPACKAGE_MSI%"

jpackage --type msi --name "中文打字練習" --app-version "%APP_VERSION%" --description "中文打字練習程式" --input "%INPUT_DIR%" --main-jar "keintest.jar" --dest "%OUTPUT_DIR%" --install-dir "中文打字練習" --icon "%ROOT%keintest.ico" --vendor "wangtate1616" --win-menu --win-shortcut --resource-dir "%ROOT%jpackage-resources"
if errorlevel 1 exit /b 1

move /Y "%JPACKAGE_MSI%" "%MSI_FILE%" >nul
if errorlevel 1 exit /b 1

echo Created "%MSI_FILE%"
