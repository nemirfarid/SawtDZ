# -*- coding: utf-8 -*-
"""
Essai de bout en bout de SawtDZ PC avec les vrais modeles (utilise par GitHub Actions).
La voix de reference est fabriquee avec espeak-ng (voix de robot, libre) : l'essai verifie
que la chaine marche (telechargement, modele, API), pas la beaute de la voix.
"""
import json
import shutil
import subprocess
import sys
import threading
import time
import urllib.request
from pathlib import Path

ICI = Path(__file__).resolve().parent
RACINE = ICI.parent
sys.path.insert(0, str(RACINE / "app"))
SORTIE = Path("essai-moteur-pc")
SORTIE.mkdir(exist_ok=True)

import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
import voix_darija as vd  # noqa: E402
import sawtdz_pc as s  # noqa: E402

REF_TEXTE = "مرحبا بكم في المدرسة، اليوم نتعلم درسا جميلا."
ref = vd.VOIX / "essai-reference.wav"
subprocess.run(["espeak-ng", "-v", "ar", "-s", "140", "-w", str(ref), REF_TEXTE], check=True)
vd.texte_ref_fichier(ref.name).write_text(REF_TEXTE, encoding="utf-8")

sys.argv = ["sawtdz_pc", "--sans-modele"]
threading.Thread(target=s.main, daemon=True).start()
B = f"http://127.0.0.1:{s.PORT}"
for _ in range(60):
    try:
        etat = json.load(urllib.request.urlopen(B + "/sawt/v1/etat"))
        break
    except Exception:
        time.sleep(2)
print("etat :", json.dumps(etat, ensure_ascii=False)[:600])

essais = [
    ("darija", dict(texte="صحيت بزاف، جربو بيوتيزي", voix=ref.name, modele="darija")),
    ("harrachi", dict(texte="صحيت بزاف، جربو بيوتيزي", voix=ref.name, modele="harrachi")),
    ("msa", dict(texte="وَهذا هُوَ العَلَمُ الوَطَنِيّ. قُلْ مَعي: العَلَم.", voix=ref.name, modele="msa", vitesse=0.9)),
    ("enfant", dict(texte="أَنا سَلْمى، هَيّا نَلْعَب!", voix=ref.name, modele="msa", hauteur=1.45)),
    ("fr", dict(texte="Bonjour les enfants ! Répète avec moi : le drapeau.", voix="kokoro:ff_siwis", modele="fr")),
    ("en", dict(texte="Hello children! Say it with me: the flag.", voix="kokoro:bf_emma", modele="en")),
]
echecs = 0
for nom, d in essais:
    t = time.time()
    req = urllib.request.Request(B + "/sawt/v1/parler", data=json.dumps(d).encode(), headers={"Content-Type": "application/json"})
    try:
        r = urllib.request.urlopen(req, timeout=3000)
        b = r.read()
        f = SORTIE / f"{nom}.wav"
        f.write_bytes(b)
        y, sr = sf.read(str(f))
        rms = float(np.sqrt(np.mean(np.square(y)))) if len(y) else 0.0
        ok = len(y) / sr > 0.8 and rms > 0.005
        echecs += 0 if ok else 1
        print(f"{'OK ' if ok else 'KO '} {nom}: {len(y) / sr:.1f} s, niveau {rms:.3f}, fait en {time.time() - t:.0f} s")
    except Exception as e:
        echecs += 1
        detail = e.read()[:300] if hasattr(e, "read") else e
        print(f"KO  {nom}: {detail}")
shutil.copy(ref, SORTIE / "reference-espeak.wav")
sys.exit(1 if echecs else 0)
