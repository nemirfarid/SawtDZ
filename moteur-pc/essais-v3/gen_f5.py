# -*- coding: utf-8 -*-
"""Modèles F5 algériens (Habibi ALG, KasbahTTS) clonant la voix SYNTHÉTIQUE Lahgtna
(aucune vraie personne). Usage : python gen_f5.py <kasbah|habibi-alg> <dossier lahgtna> <sortie>"""
import json, re, sys, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import numpy as np, soundfile as sf, torch
import voix_darija as vd
from f5_tts.infer.utils_infer import preprocess_ref_audio_text
from habibi_tts.infer.utils_infer import infer_process

nom, dlah, sortie = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3])
sortie.mkdir(parents=True, exist_ok=True)
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))
choix = json.loads((dlah / "reference.json").read_text(encoding="utf-8"))
ref_wav, ref_txt = choix["wav"], choix["texte"]
print("reference synthetique :", ref_wav, "::", ref_txt, flush=True)
mdl = vd.modele("KasbahTTS (darija algérienne)" if nom == "kasbah" else "Habibi ALG (algérien, 2e modèle)")
voc = vd.vocoder()
ra, rt = preprocess_ref_audio_text(str(dlah / ref_wav), ref_txt)
TK = re.compile(r"[\u064B-\u0652\u0670]")
for graine in (11, 23):
    morceaux = []
    for i, txt in enumerate(P["v1"], 1):
        torch.manual_seed(graine * 10 + i); t = time.time()
        w, sr, _ = infer_process(ra, rt, TK.sub("", txt), mdl, voc, nfe_step=32, speed=1.0)
        w = np.asarray(w, dtype=np.float32)
        sf.write(sortie / f"{nom}-v1-s{graine}-l{i}.wav", w, sr)
        print(f"{nom} s{graine} l{i}: {len(w)/sr:.1f}s en {time.time()-t:.0f}s", flush=True)
        morceaux += [w, np.zeros(int(0.35 * sr), np.float32)]
    sf.write(sortie / f"{nom}-v1-s{graine}.wav", np.concatenate(morceaux[:-1]), sr)
