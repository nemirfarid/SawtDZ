#!/usr/bin/env bash
# Copie un dossier de sortie dans la branche voix-gemini-resultats (sans toucher aux autres branches).
# Usage : publier.sh <dossier_source> <chemin_dans_la_branche> <message>
set -u
SRC="$(cd "$1" && pwd)"; DEST="$2"; MSG="$3"
URL="https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"
for essai in 1 2 3 4; do
  rm -rf /tmp/res && mkdir -p /tmp/res && cd /tmp/res
  git init -q && git config user.name "github-actions[bot]" \
    && git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git remote add origin "$URL"
  if git fetch -q --depth 1 origin voix-gemini-resultats 2>/dev/null; then
    git checkout -q -b r FETCH_HEAD
  else
    git checkout -q --orphan r
  fi
  mkdir -p "$DEST" && cp -r "$SRC/." "$DEST/"
  git add -A && git commit -qm "$MSG" || { echo "rien à publier"; exit 0; }
  if git push -q origin r:voix-gemini-resultats; then echo "publié dans voix-gemini-resultats/$DEST"; exit 0; fi
  sleep $((essai * 7))
done
echo "::warning::publication impossible" ; exit 1
