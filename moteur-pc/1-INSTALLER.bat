@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title SawtDZ PC - installation
echo.
echo  ==========================================================
echo    SawtDZ PC - installation (une seule fois)
echo  ==========================================================
echo   Il faut Internet : environ 3 Go a telecharger, 5 Go avec une carte NVIDIA.
echo   Il faut aussi de la place sur le disque : au moins 10 Go libres
echo   pendant l'installation ^(environ 7 Go restent ensuite^).
echo   Pour installer sur un autre disque ^(D:^), mets tout le dossier VOIX_DARIJA
echo   sur ce disque et lance 1-INSTALLER.bat depuis la-bas.
echo   Compte 20 a 60 minutes. Ne ferme pas cette fenetre.
echo   Si ca coupe, relance ce fichier : il reprend ou il s'est arrete.
echo.
set "ICI=%~dp0"
set "UV=%ICI%outils\uv.exe"
set "UV_PYTHON_INSTALL_DIR=%ICI%outils\python"
set "UV_CACHE_DIR=%ICI%outils\cache"
set "UV_LINK_MODE=hardlink"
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
rem Dossier deplace (ex. de C: vers D:) : l'ancien Python ne marche plus, on le refait.
if exist "%PY%" (
  "%PY%" -c "pass" >nul 2>nul || rmdir /s /q "%ICI%env"
)
if not exist "%PY%" "%UV%" venv --python 3.11 --python-preference only-managed "%ICI%env"
if not exist "%PY%" goto erreur

echo.
echo [2/3] Installation du moteur de voix...
"%UV%" pip install --python "%PY%" -r "%ICI%app\requirements-windows.txt"
if errorlevel 1 goto erreur
where nvidia-smi >nul 2>nul
if errorlevel 1 goto sanscarte
"%PY%" -c "import torch, sys; sys.exit(0 if torch.version.cuda else 1)" >nul 2>nul
if not errorlevel 1 goto sanscarte
echo  Carte graphique NVIDIA trouvee : j'ajoute la version rapide (2 Go de plus).
"%UV%" pip install --python "%PY%" --reinstall-package torch --reinstall-package torchaudio torch==2.8.0 torchaudio==2.8.0 --index-url https://download.pytorch.org/whl/cu126
if errorlevel 1 echo  La version rapide n'a pas pu s'installer : l'outil marchera quand meme, plus lentement.
:sanscarte

echo.
echo [3/3] Telechargement des voix darija, francais et anglais (environ 1,8 Go)...
"%PY%" "%ICI%app\sawtdz_pc.py" --telecharger
if errorlevel 1 goto erreur

echo.
echo  Je vide le cache d'installation pour liberer de la place...
"%UV%" cache clean >nul 2>nul
echo.
echo  ==========================================================
echo    Installation terminee.
echo    Double-clique maintenant sur 2-LANCER.bat
echo  ==========================================================
pause
exit /b 0

:erreur
echo.
echo  Une etape a echoue.
echo  - Si le message parle d'"Espace insuffisant" : le disque est plein.
echo    Libere au moins 10 Go ^(ou mets le dossier VOIX_DARIJA sur D:^),
echo    puis relance 1-INSTALLER.bat.
echo  - Sinon, verifie Internet puis relance 1-INSTALLER.bat.
echo  Si ca echoue encore, fais une capture de cette fenetre et envoie-la.
pause
exit /b 1
