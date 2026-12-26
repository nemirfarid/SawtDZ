@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title SawtDZ PC - installation
echo.
echo  ==========================================================
echo    SawtDZ PC - installation (une seule fois)
echo  ==========================================================
echo   Il faut Internet : environ 3 Go a telecharger, 5 Go avec une carte NVIDIA.
echo   Compte 20 a 60 minutes. Ne ferme pas cette fenetre.
echo   Si ca coupe, relance ce fichier : il reprend ou il s'est arrete.
echo.
set "ICI=%~dp0"
set "UV=%ICI%outils\uv.exe"
set "UV_PYTHON_INSTALL_DIR=%ICI%outils\python"
set "UV_CACHE_DIR=%ICI%outils\cache"
set "UV_LINK_MODE=copy"
set "HF_HOME=%ICI%modeles\hf"
set "HF_HUB_DISABLE_TELEMETRY=1"
set "PYTHONUTF8=1"
set "GRADIO_ANALYTICS_ENABLED=False"
set "PY=%ICI%env\Scripts\python.exe"

if not exist "%UV%" (
  echo  Le fichier outils\uv.exe manque. Decompresse tout le dossier VOIX_DARIJA puis relance.
  goto erreur
)

echo [1/3] Installation de Python, dans ce dossier seulement...
if not exist "%PY%" "%UV%" venv --python 3.11 --python-preference only-managed "%ICI%env"
if not exist "%PY%" goto erreur

echo.
echo [2/3] Installation du moteur de voix...
"%UV%" pip install --python "%PY%" -r "%ICI%app\requirements-windows.txt"
if errorlevel 1 goto erreur
where nvidia-smi >nul 2>nul
if errorlevel 1 goto sanscarte
echo  Carte graphique NVIDIA trouvee : j'ajoute la version rapide (2 Go de plus).
"%UV%" pip install --python "%PY%" --reinstall-package torch --reinstall-package torchaudio torch==2.8.0 torchaudio==2.8.0 --index-url https://download.pytorch.org/whl/cu126
if errorlevel 1 echo  La version rapide n'a pas pu s'installer : l'outil marchera quand meme, plus lentement.
:sanscarte

echo.
echo [3/3] Telechargement des voix darija, francais et anglais (environ 1,8 Go)...
"%PY%" "%ICI%app\sawtdz_pc.py" --telecharger
if errorlevel 1 goto erreur

echo.
echo  ==========================================================
echo    Installation terminee.
echo    Double-clique maintenant sur 2-LANCER.bat
echo  ==========================================================
pause
exit /b 0

:erreur
echo.
echo  Une etape a echoue. Verifie Internet puis relance 1-INSTALLER.bat.
echo  Si ca echoue encore, fais une capture de cette fenetre et envoie-la.
pause
exit /b 1
