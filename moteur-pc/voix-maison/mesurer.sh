#!/bin/bash
# Prépare un dossier de WAV à mesurer à partir des MP3 de la branche voix-maison-resultats.
set -e; shopt -s nullglob
mkdir -p tout
git clone -q --depth 1 -b voix-maison-resultats "https://github.com/$1.git" res
for f in res/etape1/chatterbox-maison-a-l*.mp3 res/etape2/*-l[123].mp3 "${@:2}"; do
  b=$(basename "$f"); b="${b%.*}"; ffmpeg -hide_banner -loglevel error -y -i "$f" -ar 24000 -ac 1 "tout/$b.wav"
done
ls tout
