@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title SawtDZ PC (voix de l'appli SawtDZ)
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
netsh advfirewall firewall show rule name="SawtDZ PC" >nul 2>&1
if errorlevel 1 (
  echo.
  echo  ##########################################################
  echo   ATTENTION : le telephone ne pourra pas joindre ce PC.
  echo   Double-clique d'abord sur 6-AUTORISER-TELEPHONE.bat
  echo   ^(une seule fois^), puis relance 2-LANCER.bat.
  echo  ##########################################################
  echo.
)
echo  Demarrage de SawtDZ PC... la page va s'ouvrir dans ton navigateur.
echo  L'adresse a ecrire dans l'appli SawtDZ va s'afficher ici.
echo  Garde cette fenetre ouverte pendant que tu utilises l'appli.
echo  Si Windows demande l'acces au reseau : coche "Reseaux prives" puis "Autoriser".
echo.
"%PY%" "%ICI%app\sawtdz_pc.py"
echo.
echo  L'outil s'est arrete.
pause
