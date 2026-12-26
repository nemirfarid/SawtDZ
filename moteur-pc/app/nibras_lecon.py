# -*- coding: utf-8 -*-
"""
NIBRAS ACADEMY : fabrique toutes les voix d'une lecon, phrase par phrase, sur ce PC.

Fichier de lecon (dossier lecons) : une phrase par ligne, sous la forme
    voix | texte arabe
voix = maitresse, salma ou amine (voix de reference dans le dossier voix : nibras-<voix>.wav).
Ajoute "-sansvoyelles" (ex. maitresse-sansvoyelles) pour lire le texte sans tachkil.
Les lignes vides et celles qui commencent par # sont ignorees.

Resultat : resultats/<nom-de-la-lecon>/001-maitresse.wav, 002-..., plus
lecon-complete.mp3 (toutes les phrases a la suite, pour ecouter) et liste.txt.
Si on relance, les phrases deja faites sont gardees : seules les manquantes sont refaites.
Pour refaire une phrase, supprime son fichier .wav puis relance.
"""

import re
import sys
import time
from pathlib import Path

import numpy as np
import soundfile as sf
import torch

import voix_darija as vd
from f5_tts.infer.utils_infer import preprocess_ref_audio_text
from habibi_tts.infer.utils_infer import infer_process

VITESSE = {"maitresse": 0.9, "salma": 1.0, "amine": 1.0}
TACHKIL = re.compile(r"[\u064B-\u0652\u0670]")


def lire_lecon(chemin):
    lignes = []
    for brut in Path(chemin).read_text(encoding="utf-8").splitlines():
        brut = brut.strip()
        if not brut or brut.startswith("#"):
            continue
        if "|" not in brut:
            raise SystemExit(f"Ligne sans « | » : {brut}")
        voix, texte = (x.strip() for x in brut.split("|", 1))
        sans = voix.endswith("-sansvoyelles")
        voix = voix.replace("-sansvoyelles", "")
        if voix not in VITESSE:
            raise SystemExit(f"Voix inconnue « {voix} » (maitresse, salma ou amine).")
        if sans:
            texte = TACHKIL.sub("", texte)
        lignes.append((voix, texte, sans))
    return lignes


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    rapide = "--rapide" in sys.argv
    chemin = Path(args[0]) if args else vd.BASE / "lecons" / "nibras-cours1-extrait.txt"
    if not chemin.exists():
        raise SystemExit(f"Fichier introuvable : {chemin}")
    lignes = lire_lecon(chemin)
    sortie = vd.RESULTATS / chemin.stem
    sortie.mkdir(parents=True, exist_ok=True)
    vd.log(f"Lecon : {chemin.name} ({len(lignes)} phrases). Resultats : {sortie}")

    refs = {}
    for voix in VITESSE:
        wav = vd.VOIX / f"nibras-{voix}.wav"
        txt = vd.VOIX / f"nibras-{voix}.txt"
        if wav.exists() and txt.exists():
            refs[voix] = preprocess_ref_audio_text(str(wav), txt.read_text(encoding="utf-8").strip(), show_info=vd.log)

    mdl = vd.modele(vd.MODELE_NIBRAS)
    voc = vd.vocoder()
    nfe = 16 if rapide else 32
    debut = time.time()
    faites = 0
    for i, (voix, texte, sans) in enumerate(lignes, 1):
        nom = f"{i:03d}-{voix}{'-sansvoyelles' if sans else ''}.wav"
        dest = sortie / nom
        if dest.exists():
            continue
        if voix not in refs:
            raise SystemExit(f"Voix de reference manquante : voix\\nibras-{voix}.wav")
        ref_audio, ref_texte = refs[voix]
        torch.manual_seed(1000 + i)
        t0 = time.time()
        wave, sr, _ = infer_process(
            ref_audio, ref_texte, texte, mdl, voc,
            nfe_step=nfe, speed=VITESSE[voix], show_info=lambda *a, **k: None,
        )
        sf.write(str(dest), np.asarray(wave, dtype=np.float32), sr)
        faites += 1
        moyenne = (time.time() - debut) / faites
        vd.log(f"[{i}/{len(lignes)}] {nom} fait en {time.time() - t0:.0f} s. Il reste environ {moyenne * (len(lignes) - i) / 60:.0f} min.")

    # Assemblage pour ecouter toute la lecon d'un coup.
    morceaux = []
    sr_final = 24000
    with open(sortie / "liste.txt", "w", encoding="utf-8") as liste:
        for i, (voix, texte, sans) in enumerate(lignes, 1):
            f = sortie / f"{i:03d}-{voix}{'-sansvoyelles' if sans else ''}.wav"
            if not f.exists():
                continue
            y, sr_final = sf.read(str(f), dtype="float32")
            morceaux += [y, np.zeros(int(0.7 * sr_final), dtype=np.float32)]
            liste.write(f"{f.name}\t{len(y) / sr_final:.2f} s\t{texte}\n")
    if morceaux:
        complet = sortie / "lecon-complete.wav"
        sf.write(str(complet), np.concatenate(morceaux), sr_final)
        try:
            vd.vers_mp3(complet, sortie / "lecon-complete.mp3")
            complet.unlink()
        except Exception as e:
            vd.log(f"MP3 impossible ({e}), je garde le WAV.")
    vd.log(f"Termine. Ouvre le dossier : {sortie}")


if __name__ == "__main__":
    main()
