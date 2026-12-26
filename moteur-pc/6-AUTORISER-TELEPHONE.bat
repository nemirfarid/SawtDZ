@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title SawtDZ PC - autoriser le telephone
rem Ouvre le port 7860 du pare-feu de Windows, seulement pour les appareils du meme reseau
rem (le telephone sur le Wi-Fi de la maison). Windows demande "Oui" une fois.

net session >nul 2>&1
if errorlevel 1 (
  echo  Windows va demander l'autorisation : clique sur "Oui".
  echo Set s = CreateObject^("Shell.Application"^) > "%TEMP%\sawtdz_admin.vbs"
  echo s.ShellExecute "%~f0", "", "%~dp0", "runas", 1 >> "%TEMP%\sawtdz_admin.vbs"
  cscript //nologo "%TEMP%\sawtdz_admin.vbs"
  del "%TEMP%\sawtdz_admin.vbs" >nul 2>&1
  exit /b 0
)

rem Si on a clique "Annuler" quand Windows a demande l'acces au reseau, il a cree une regle
rem qui BLOQUE le Python de SawtDZ PC : on retire seulement les regles de ce Python-la.
for /r "%~dp0outils\python" %%P in (python.exe) do if exist "%%P" netsh advfirewall firewall delete rule name=all program="%%P" >nul 2>&1
if exist "%~dp0env\Scripts\python.exe" netsh advfirewall firewall delete rule name=all program="%~dp0env\Scripts\python.exe" >nul 2>&1
netsh advfirewall firewall delete rule name="SawtDZ PC" >nul 2>&1
netsh advfirewall firewall add rule name="SawtDZ PC" dir=in action=allow protocol=TCP localport=7860 remoteip=localsubnet profile=any
if errorlevel 1 (
  echo.
  echo  L'autorisation n'a pas marche. Fais une capture de cette fenetre et envoie-la.
  pause
  exit /b 1
)
echo.
echo  ==========================================================
echo    C'est fait : le telephone peut maintenant joindre SawtDZ PC
echo    (seulement depuis le Wi-Fi de la maison).
echo    Relance 2-LANCER.bat si ce n'est pas deja fait,
echo    puis touche "Tester" dans l'appli.
echo  ==========================================================
pause
