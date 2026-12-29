# -*- coding: utf-8 -*-
"""Voix darija par OmniVoice (base k2-fsa, langue arq) ou Lahgtna-OmniVoice (dialecte dz).
Mode « voice design » : aucune voix de référence, la voix est décrite par des attributs.
Usage : python gen_omni.py <lahgtna|omnivoice> <dossier sortie>"""
import json, sys, time
from pathlib import Path
import numpy as np, soundfile as sf, torch
from omnivoice import OmniVoice

moteur, sortie = sys.argv[1], Path(sys.argv[2])
sortie.mkdir(parents=True, exist_ok=True)
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))
depot, langue = {"lahgtna": ("oddadmix/lahgtna-omnivoice-v2", "dz"), "omnivoice": ("k2-fsa/OmniVoice", "arq")}[moteur]
torch.set_num_threads(4)
t0 = time.time()
model = OmniVoice.from_pretrained(depot, device_map="cpu", dtype=torch.float32)
print("modele charge", depot, f"{time.time()-t0:.0f}s", flush=True)
sr = model.sampling_rate
for var in ("v1", "v2"):
    for graine in (7, 21, 42):
        morceaux = []
        for i, txt in enumerate(P[var], 1):
            torch.manual_seed(graine * 100 + i)
            t = time.time()
            a = model.generate(text=txt, language=langue, instruct="female, young adult")[0]
            a = np.asarray(a, dtype=np.float32)
            sf.write(sortie / f"{moteur}-{var}-s{graine}-l{i}.wav", a, sr)
            print(f"{moteur} {var} s{graine} l{i}: {len(a)/sr:.1f}s audio en {time.time()-t:.0f}s", flush=True)
            morceaux += [a, np.zeros(int(0.35 * sr), np.float32)]
        sf.write(sortie / f"{moteur}-{var}-s{graine}.wav", np.concatenate(morceaux[:-1]), sr)

# Référence synthétique pour les modèles F5 (lignes 1 et 2, graine 7, texte v1 sans tachkil)
if moteur == "lahgtna":
    import re
    a1, _ = sf.read(sortie / "lahgtna-v1-s7-l1.wav", dtype="float32")
    a2, _ = sf.read(sortie / "lahgtna-v1-s7-l2.wav", dtype="float32")
    sf.write(sortie / "reference.wav", np.concatenate([a1, np.zeros(int(0.3 * sr), np.float32), a2, np.zeros(int(0.4 * sr), np.float32)]), sr)
    tk = re.compile(r"[\u064B-\u0652\u0670]")
    (sortie / "reference.json").write_text(json.dumps({"wav": "reference.wav", "texte": tk.sub("", P["v1"][0] + " " + P["v1"][1])}, ensure_ascii=False), encoding="utf-8")
