#!/bin/bash
# Ajoute les extraits fabriqués (MP3) et l'état de l'entraînement sur la branche voix-maison-resultats.
set -e; shopt -s nullglob
D="$1"; TOKEN="$2"; REPO="$3"
git clone -q --depth 1 -b voix-maison-resultats "https://x-access-token:${TOKEN}@github.com/${REPO}.git" depot || { mkdir depot; cd depot; git init -q -b voix-maison-resultats; cd ..; }
mkdir -p depot/etape2
for f in "$D"/*.wav; do ffmpeg -hide_banner -loglevel error -y -i "$f" -ar 24000 -ac 1 -c:a libmp3lame -b:a 160k "depot/etape2/$(basename "${f%.wav}").mp3"; done
[ -f "$D/etat.json" ] && python -c "import json,sys;e=json.load(open('$D/etat.json'));e.pop('pertes',None);json.dump(e,open('depot/etape2/etat-$D.json','w'))"
cd depot && git config user.name github-actions && git config user.email github-actions@users.noreply.github.com
git add -A && git commit -qm "Voix maison : extraits après $D" && git push -q "https://x-access-token:${TOKEN}@github.com/${REPO}.git" HEAD:voix-maison-resultats
