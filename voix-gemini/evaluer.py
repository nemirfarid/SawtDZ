# -*- coding: utf-8 -*-
"""Mesures objectives des voix fabriquees (on ne peut pas les ecouter ici) :
1) dialecte reconnu par un classifieur de dialectes arabes (probabilite « algerien ») ;
2) ecart entre le texte voulu et ce que Whisper entend (0 = tout compris) ;
3) debit (caracteres par seconde) et duree.
La voix de reference (celle d'AI Studio jugee bonne) est mesuree de la meme facon pour comparer.
Usage : python evaluer.py <dossier_voix> <lot.json> <reference.wav> <texte_reference_cle>"""
import json, re, sys
from pathlib import Path
import numpy as np, soundfile as sf, torch
from scipy.signal import resample_poly

D, LOT, REF = Path(sys.argv[1]), json.loads(Path(sys.argv[2]).read_text(encoding="utf-8")), Path(sys.argv[3])
TEXTES = LOT.get("textes", {})
res = {"mesures": [], "erreurs": []}

def charger(f, sr_v=16000):
    a, sr = sf.read(str(f), dtype="float32", always_2d=True)
    a = a.mean(axis=1)
    return resample_poly(a, sr_v, sr).astype(np.float32) if sr != sr_v else a

try:
    from transformers import AutoFeatureExtractor, AutoModelForAudioClassification
    mid = "masterofaudio2077/Lisan_Dialect_Classification"
    ext = AutoFeatureExtractor.from_pretrained(mid)
    clf = AutoModelForAudioClassification.from_pretrained(mid, trust_remote_code=True).eval()
    lab = clf.config.id2label
    def dialecte(f):
        a = charger(f, ext.sampling_rate)[: 30 * ext.sampling_rate]
        b = ext([a], sampling_rate=ext.sampling_rate, padding=True, return_attention_mask=True, return_tensors="pt")
        b.pop("audio_chunk_index", None)
        with torch.inference_mode():
            p = torch.softmax(clf(**b).logits[0].float(), -1)
        top = sorted(((float(p[i]), lab[i]) for i in range(len(p))), reverse=True)[:3]
        alg = next((float(p[i]) for i in range(len(p)) if re.search(r"alg|lger|dz", str(lab[i]), re.I)), None)
        return {"algerien": None if alg is None else round(alg, 3), "top3": [[n, round(v, 3)] for v, n in top]}
except Exception as e:  # noqa
    res["erreurs"].append(f"classifieur dialecte : {e!r}")
    dialecte = lambda f: None

from transformers import pipeline
asr = pipeline("automatic-speech-recognition", model="openai/whisper-large-v3-turbo", device="cpu")
def ecouter(f):
    return asr({"raw": charger(f), "sampling_rate": 16000}, return_timestamps=True,
               generate_kwargs={"language": "arabic", "task": "transcribe"})["text"].strip()

TK = re.compile(r"[\u064B-\u0652\u0670]")
def norm(t):
    t = TK.sub("", t)
    for x, y in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ى", "ي"), ("ة", "ه"), ("ث", "ت"), ("ڨ", "ق"), ("ڤ", "ف")):
        t = t.replace(x, y)
    return re.sub(r"[^\u0621-\u064A]", "", t)
def cer(r, h):
    r, h = norm(r), norm(h); d = list(range(len(h) + 1))
    for a in range(1, len(r) + 1):
        prev, d[0] = d[0], a
        for b in range(1, len(h) + 1):
            cur = d[b]; d[b] = min(d[b] + 1, d[b - 1] + 1, prev + (r[a - 1] != h[b - 1])); prev = cur
    return round(min(1.0, d[len(h)] / max(len(r), 1)), 3)

def mesurer(nom, f, texte):
    a, sr = sf.read(str(f), dtype="float32", always_2d=True)
    duree = len(a) / sr
    m = {"id": nom, "duree_s": round(duree, 2)}
    try:
        m["dialecte"] = dialecte(f)
    except Exception as e:
        m["dialecte"] = None; res["erreurs"].append(f"{nom} dialecte : {e!r}")
    try:
        h = ecouter(f); m["whisper"] = h
        if texte and re.search(r"[\u0621-\u064A]", texte):
            m["ecart_texte"] = cer(texte, h)
    except Exception as e:
        res["erreurs"].append(f"{nom} whisper : {e!r}")
    if texte:
        m["debit_car_s"] = round(len(re.sub(r"\s", "", texte)) / max(duree, 0.1), 1)
    print(json.dumps(m, ensure_ascii=False))
    return m

ref_cle = sys.argv[4] if len(sys.argv) > 4 else ""
if REF.exists():
    res["reference"] = mesurer("reference-ai-studio", REF, TEXTES.get(ref_cle, ""))
for p in LOT.get("prises", []):
    f = D / f"{p['id']}.wav"
    if f.exists():
        cle = p.get("texte_ref", p["texte"])
        res["mesures"].append(mesurer(p["id"], f, TEXTES.get(cle, cle)))
for f in sorted(D.glob("voix-concue-*-apercu.wav")):
    res["mesures"].append(mesurer(f.stem, f, ""))
(D / "mesures.json").write_text(json.dumps(res, ensure_ascii=False, indent=2), encoding="utf-8")
