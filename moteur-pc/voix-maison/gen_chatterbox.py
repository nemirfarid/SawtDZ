# -*- coding: utf-8 -*-
"""Étape 2 (essai sans entraînement) : Chatterbox Multilingual (Resemble AI, licence MIT pour le code ET
les poids, arabe pris en charge) fabrique les 3 phrases BEAUTIZY.
Voix « maison » = mélange : l'empreinte de voix (speaker embedding + x-vector) est la MOYENNE de 12 locutrices
algériennes du corpus Omnilingual (CC BY 4.0), donc elle n'appartient à aucune d'elles. Seul l'extrait
d'amorce (rythme, accent) vient d'une locutrice ; on compare 2 amorces et une voix non mélangée.
Usage : python gen_chatterbox.py <vivier> <sortie>"""
import json, re, sys, time
from pathlib import Path
import librosa, numpy as np, soundfile as sf, torch
from chatterbox.mtl_tts import ChatterboxMultilingualTTS
from chatterbox.models.s3tokenizer import S3_SR
from chatterbox.models.s3gen import S3GEN_SR

V, S = Path(sys.argv[1]), Path(sys.argv[2]); S.mkdir(parents=True, exist_ok=True)
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))
viv = json.loads((V / "vivier.json").read_text(encoding="utf-8"))
torch.set_num_threads(4)
m = ChatterboxMultilingualTTS.from_pretrained(device="cpu")

# empreintes moyennes sur tout le vivier
ve_l, xv_l = [], []
for c in viv:
    w24, _ = librosa.load(str(V / c["fichier"]), sr=S3GEN_SR)
    w16 = librosa.resample(w24, orig_sr=S3GEN_SR, target_sr=S3_SR)
    ve_l.append(torch.from_numpy(m.ve.embeds_from_wavs([w16], sample_rate=S3_SR)).mean(0))
    with torch.inference_mode():
        xv_l.append(m.s3gen.speaker_encoder.inference(torch.from_numpy(w16).float().unsqueeze(0)).squeeze(0))
ve_moy = torch.stack(ve_l).mean(0, keepdim=True); ve_moy = ve_moy / ve_moy.norm(dim=-1, keepdim=True)
xv_moy = torch.stack(xv_l).mean(0, keepdim=True)
print(f"vivier : {len(viv)} extraits, {len({c['locuteur'] for c in viv})} locutrices", flush=True)

TK = re.compile(r"[\u064B-\u0652\u0670]")
amorces = [c for c in viv if c["fichier"].endswith("-1.wav")]
configs = [("maison-a", amorces[0], True), ("maison-b", amorces[1], True), ("pure-a", amorces[0], False)]
infos = {}
for nom, amorce, melange in configs:
    m.prepare_conditionals(str(V / amorce["fichier"]), exaggeration=0.5)
    if melange:
        m.conds.t3.speaker_emb = ve_moy.to(m.conds.t3.speaker_emb.dtype)
        m.conds.gen["embedding"] = xv_moy.to(m.conds.gen["embedding"].dtype)
    infos[nom] = {"amorce": amorce["fichier"], "melange": melange}
    morceaux = []
    for i, txt in enumerate(P["v1"], 1):
        torch.manual_seed(100 + i); t = time.time()
        w = m.generate(TK.sub("", txt), language_id="ar", cfg_weight=0.5, temperature=0.8)
        w = w.squeeze().cpu().numpy().astype(np.float32)
        sf.write(S / f"chatterbox-{nom}-l{i}.wav", w, m.sr)
        print(f"{nom} l{i}: {len(w)/m.sr:.1f}s en {time.time()-t:.0f}s", flush=True)
        morceaux += [w, np.zeros(int(0.35 * m.sr), np.float32)]
    sf.write(S / f"chatterbox-{nom}.wav", np.concatenate(morceaux[:-1]), m.sr)
(S / "configs.json").write_text(json.dumps(infos, ensure_ascii=False, indent=1), encoding="utf-8")
