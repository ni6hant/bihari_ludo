@echo off
REM ---------------------------------------------------------------------------
REM Builds the signed release APK and the Play Store AAB.
REM
REM Signing material can stay outside this project. Either:
REM   * pass the absolute path to keystore.properties as the first argument:
REM         build-release.bat "D:\secure\bihari\keystore.properties"
REM   * or set BIHARI_KEYSTORE_PROPERTIES to that absolute path
REM   * or keep keystore.properties in the project root (default)
REM
REM The storeFile= line inside keystore.properties may be absolute too, e.g.
REM         storeFile=D:\secure\bihari\keystore.jks
REM Outputs are copied to dist\ with the version name baked in.
REM ---------------------------------------------------------------------------
setlocal

cd /d "%~dp0"

set "KEYSTORE_PROPERTIES=%~dp0keystore.properties"
if not "%~1"=="" set "KEYSTORE_PROPERTIES=%~1"
if not "%BIHARI_KEYSTORE_PROPERTIES%"=="" set "KEYSTORE_PROPERTIES=%BIHARI_KEYSTORE_PROPERTIES%"

if not exist "%KEYSTORE_PROPERTIES%" (
    echo ERROR: keystore.properties not found at:
    echo        %KEYSTORE_PROPERTIES%
    echo Pass its absolute path as the first argument or set BIHARI_KEYSTORE_PROPERTIES.
    exit /b 1
)

set "VERSION_CODE="
set "VERSION_NAME="
for /f "tokens=1,* delims==" %%A in ('findstr /b "bihari.versionCode=" gradle.properties') do set "VERSION_CODE=%%B"
for /f "tokens=1,* delims==" %%A in ('findstr /b "bihari.versionName=" gradle.properties') do set "VERSION_NAME=%%B"
if "%VERSION_NAME%"=="" (
    echo ERROR: bihari.versionName missing from gradle.properties
    exit /b 1
)

REM Read storeFile from the properties file and normalize it to forward
REM slashes. Java properties treat backslash as an escape, so a Windows path
REM would otherwise lose its separators.
set "STORE_FILE="
for /f "usebackq tokens=1,* delims==" %%A in ("%KEYSTORE_PROPERTIES%") do (
    if /i "%%A"=="storeFile" set "STORE_FILE=%%B"
)
if defined STORE_FILE set "STORE_FILE=%STORE_FILE:\=/%"

echo Building Bihari Ludo %VERSION_NAME% ^(%VERSION_CODE%^) with signing from:
echo   %KEYSTORE_PROPERTIES%
echo.

REM Remove --offline if your machine can download dependencies.
call gradlew.bat --offline :app:assembleRelease :app:bundleRelease "-Pbihari.keystoreProperties=%KEYSTORE_PROPERTIES%" "-Pbihari.storeFile=%STORE_FILE%"
if errorlevel 1 (
    echo.
    echo BUILD FAILED.
    exit /b 1
)

set "DIST=%~dp0dist"
if not exist "%DIST%" mkdir "%DIST%"
copy /y "app\build\outputs\apk\release\app-release.apk" "%DIST%\bihari-ludo-%VERSION_NAME%.apk" >nul
copy /y "app\build\outputs\bundle\release\app-release.aab" "%DIST%\bihari-ludo-%VERSION_NAME%.aab" >nul

echo.
echo DONE - signed artifacts for %VERSION_NAME% ^(%VERSION_CODE%^):
echo   %DIST%\bihari-ludo-%VERSION_NAME%.apk   (install / GitHub release)
echo   %DIST%\bihari-ludo-%VERSION_NAME%.aab   (upload to Play Console)
echo.
echo Remember to increase bihari.versionCode in gradle.properties before the next upload.
endlocal
