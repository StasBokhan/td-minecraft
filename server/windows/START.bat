@echo off
chcp 65001 >nul
title TD server
cd /d "%~dp0"
if exist "%~dp0server.ps1" goto start
echo.
echo Сначала распакуй архив целиком: правой кнопкой по нему, "Alle extrahieren" или "Извлечь все".
echo Потом запусти START.bat из распакованной папки.
echo.
pause
exit /b 1

:start
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0server.ps1" %*
echo.
pause
