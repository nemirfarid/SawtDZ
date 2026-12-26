@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title NIBRAS ACADEMY - Essai des voix (8 phrases, environ 10 a 20 minutes)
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
echo  Essai des voix (8 phrases, environ 10 a 20 minutes)
echo  La premiere fois, le modele d'arabe standard se telecharge (1,4 Go).
echo  Ne ferme pas cette fenetre. Tu peux utiliser ton PC pendant ce temps.
echo.
"%PY%" "%ICI%app\nibras_lecon.py" "%ICI%lecons\nibras-cours1-extrait.txt"
echo.
if exist "%ICI%resultats\nibras-cours1-extrait" start "" "%ICI%resultats\nibras-cours1-extrait"
pause
