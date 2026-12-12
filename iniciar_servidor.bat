@echo off
rem Abre el tunel adb reverse (si hay un emulador encendido) y levanta el servidor Ktor.
rem Con el tunel, la app del emulador usa http://127.0.0.1:8080
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\tunel-adb.ps1"
if errorlevel 1 echo Sin tunel: abra el emulador y ejecute scripts\tunel-adb.ps1, o use http://10.0.2.2:8080
cd /d "%~dp0servidor"
rem Ruta completa: algunos entornos (NoDefaultCurrentDirectoryInExePath) no buscan en la carpeta actual
call "%~dp0servidor\gradlew.bat" run
