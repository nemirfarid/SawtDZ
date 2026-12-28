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

def _norm(t):
    t = TACHKIL.sub("", t)
    for x, y in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ى", "ي"), ("ة", "ه")):
        t = t.replace(x, y)
    return re.sub(r"[^\u0621-\u064A]", "", t)


def cer(ref, hyp):
    r, h = _norm(ref), _norm(hyp)
    d = list(range(len(h) + 1))
    for a in range(1, len(r) + 1):
        prev, d[0] = d[0], a
        for b in range(1, len(h) + 1):
            cur = d[b]
            d[b] = min(d[b] + 1, d[b - 1] + 1, prev + (r[a - 1] != h[b - 1]))
            prev = cur
    return min(1.0, d[len(h)] / max(len(r), 1))


lignes = [ln.strip() for ln in fichier.read_text(encoding="utf-8").splitlines() if ln.strip()]
moitie = (len(lignes) + 1) // 2
numeros = list(range(len(lignes)))
if partie == "a":
    numeros = numeros[:moitie]
elif partie == "b":
    numeros = numeros[moitie:]
elif partie.isdigit():
    numeros = [int(partie) - 1]
VITESSE = float(__import__("os").environ.get("VOIX_VITESSE", "1.0"))
PRISES = int(__import__("os").environ.get("VOIX_PRISES", "1"))
pause = np.zeros(int(0.35 * 24000), dtype=np.float32)
morceaux = []
for i in numeros:
    ln = lignes[i]
    texte = TACHKIL.sub("", ln).replace("...", "،").replace("…", "،")
    if nom_modele == "el-harrachi":
        texte = dp.normaliser_darija(texte)
    f = S / f"{sortie_nom}-{nom_modele}-ligne{i + 1:02d}.wav"
    meilleure = None
    for prise, graine in enumerate([11, 23, 37, 59][:PRISES]):
        torch.manual_seed(graine)
        t = time.time()
        wave, sr, _ = infer_process(ref_audio, ref_txt, texte, mdl, voc, nfe_step=32, speed=VITESSE)
        wave = np.asarray(wave, dtype=np.float32)
        sf.write(str(f), wave, sr)
        entendu = vd.transcrire(str(f))
        ecart = cer(texte, entendu)
        print(f"ligne {i + 1} prise {prise + 1} : {len(wave) / sr:.1f} s en {time.time() - t:.0f} s, ecart {ecart:.2f} :: {texte} => {entendu}", flush=True)
        if meilleure is None or ecart < meilleure[0]:
            meilleure = (ecart, wave)
        if ecart == 0:
            break
    wave = meilleure[1]
    sf.write(str(f), wave, 24000)
    vd.vers_mp3(f, f.with_suffix(".mp3"))
    f.unlink()
    print(f"ligne {i + 1} gardee : ecart {meilleure[0]:.2f}", flush=True)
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
