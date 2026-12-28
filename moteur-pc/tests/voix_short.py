# -*- coding: utf-8 -*-
"""Fabrique sur GitHub la voix darija d'un texte (une ligne = une phrase), en MP3.

Usage : python voix_short.py <modele> <fichier texte> <nom de sortie>
  modele = kasbah | habibi-alg | el-harrachi
"""
import re
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
import torch  # noqa: E402

import darija_plus as dp  # noqa: E402
import voix_darija as vd  # noqa: E402
import voix_exemples as ve  # noqa: E402
from f5_tts.infer.utils_infer import preprocess_ref_audio_text  # noqa: E402
from habibi_tts.infer.utils_infer import infer_process  # noqa: E402

nom_modele, fichier, sortie_nom = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
partie = sys.argv[4] if len(sys.argv) > 4 else "tout"  # a = 1re moitie des lignes, b = 2e moitie
S = Path("voix-short")
S.mkdir(exist_ok=True)
TACHKIL = re.compile(r"[\u064B-\u0652\u0670]")

if nom_modele == "el-harrachi":
    mdl = dp.charger_harrachi(vd.MODELES)
elif nom_modele == "kasbah":
    mdl = vd.modele("KasbahTTS (darija algérienne)")
else:
    mdl = vd.modele("Habibi ALG (algérien, 2e modèle)")
voc = vd.vocoder()

ve.ajouter_voix_algeriennes(vd.VOIX, vd.MODELES, vd.FFMPEG, log=print)
ref = sorted(vd.VOIX.glob("algerienne-*.wav"))[0]
ref24 = S / "ref.wav"
vd.vers_wav(ref, ref24, max_s=15)
# Texte exact de la voix (fourni par le corpus) : bien plus sur que la transcription automatique.
exact = vd.VOIX / f"{ref.stem}.txt"
ref_txt = exact.read_text(encoding="utf-8").strip() if exact.exists() else (vd.lire_texte_ref(ref.name) or vd.transcrire(str(ref24)))
print("voix de reference :", ref.name, "::", ref_txt, flush=True)
ref_audio, ref_txt = preprocess_ref_audio_text(str(ref24), ref_txt)

lignes = [ln.strip() for ln in fichier.read_text(encoding="utf-8").splitlines() if ln.strip()]
moitie = (len(lignes) + 1) // 2
numeros = list(range(len(lignes)))
if partie == "a":
    numeros = numeros[:moitie]
elif partie == "b":
    numeros = numeros[moitie:]
pause = np.zeros(int(0.35 * 24000), dtype=np.float32)
morceaux = []
for i in numeros:
    ln = lignes[i]
    texte = TACHKIL.sub("", ln).replace("...", "،").replace("…", "،")
    if nom_modele == "el-harrachi":
        texte = dp.normaliser_darija(texte)
    torch.manual_seed(11)
    t = time.time()
    wave, sr, _ = infer_process(ref_audio, ref_txt, texte, mdl, voc, nfe_step=32, speed=1.0)
    wave = np.asarray(wave, dtype=np.float32)
    f = S / f"{sortie_nom}-{nom_modele}-ligne{i + 1:02d}.wav"
    sf.write(str(f), wave, sr)
    vd.vers_mp3(f, f.with_suffix(".mp3"))
    f.unlink()
    entendu = vd.transcrire(str(f.with_suffix(".mp3")))
    print(f"ligne {i + 1} : {len(wave) / sr:.1f} s en {time.time() - t:.0f} s :: {texte} => {entendu}", flush=True)
    morceaux += [wave, pause]
if partie != "tout":
    ref24.unlink()
    sys.exit(0)
tout = S / f"{sortie_nom}-{nom_modele}.wav"
sf.write(str(tout), np.concatenate(morceaux[:-1]), 24000)
vd.vers_mp3(tout, tout.with_suffix(".mp3"))
tout.unlink()
ref24.unlink()
print("fini :", tout.with_suffix(".mp3"))
