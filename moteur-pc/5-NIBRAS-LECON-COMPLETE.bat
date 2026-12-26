@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title NIBRAS ACADEMY - Lecon complete (106 phrases, 1 a 3 heures)
set "ICI=%~dp0"
set "PY=%ICI%env\Scripts\python.exe"
if not exist "%PY%" (
  echo  Lance d'abord 1-INSTALLER.bat
  pause
  exit /b 1
)
set "HF_HOME=%ICI%modeles\hf"
set "HF_HUB_DISABLE_TELEMETRY=1"
set "PYTHONUTF8=1"
set "GRADIO_ANALYTICS_ENABLED=False"
if /i "%~1"=="cpu" set "CUDA_VISIBLE_DEVICES=-1"
echo  Lecon complete (106 phrases, 1 a 3 heures)
echo  La premiere fois, le modele d'arabe standard se telecharge (1,4 Go).
echo  Ne ferme pas cette fenetre. Tu peux utiliser ton PC pendant ce temps.
echo.
"%PY%" "%ICI%app\nibras_lecon.py" "%ICI%lecons\nibras-cours1.txt"
echo.
if exist "%ICI%resultats\nibras-cours1" start "" "%ICI%resultats\nibras-cours1"
pause
