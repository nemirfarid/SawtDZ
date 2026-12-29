# -*- coding: utf-8 -*-
"""Mesures objectives (je ne peux pas écouter) :
1) dialecte reconnu par un classifieur de dialectes arabes (20 pays + fusha), probabilité « algérien » ;
2) écart de transcription (Whisper large-v3-turbo) entre le texte voulu et ce qui est entendu.
Calibrage : 5 vraies voix algériennes du corpus Omnilingual (CC BY 4.0, mesure seulement) et une phrase en fusha."""
import json, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import numpy as np, soundfile as sf, torch
from scipy.signal import resample_poly

D = Path(sys.argv[1])
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))
res = {"groupes": {}, "calibrage": {}, "erreurs": []}

def charger(f, sr_v=16000):
    a, sr = sf.read(str(f), dtype="float32", always_2d=True)
    a = a.mean(axis=1)
    return resample_poly(a, sr_v, sr).astype(np.float32) if sr != sr_v else a

# --- dialecte
try:
    from transformers import AutoFeatureExtractor, AutoModelForAudioClassification
    mid = "masterofaudio2077/Lisan_Dialect_Classification"
    ext = AutoFeatureExtractor.from_pretrained(mid)
    clf = AutoModelForAudioClassification.from_pretrained(mid, trust_remote_code=True, dtype="float32").eval()
    lab = clf.config.id2label
    def dialecte(f):
        a = charger(f, ext.sampling_rate)[: 30 * ext.sampling_rate]
        b = ext([a], sampling_rate=ext.sampling_rate, padding=True, return_attention_mask=True, return_tensors="pt")
        b.pop("audio_chunk_index", None)
        with torch.inference_mode():
            p = torch.softmax(clf(**b).logits[0], -1)
        top = sorted(((float(p[i]), lab[i]) for i in range(len(p))), reverse=True)[:3]
        alg = next((float(p[i]) for i in range(len(p)) if "lger" in lab[i]), None)
        return {"algerien": alg, "top3": [[n, round(v, 3)] for v, n in top]}
except Exception as e:  # noqa
    res["erreurs"].append(f"classifieur dialecte : {e!r}")
    dialecte = lambda f: None

# --- transcription
from transformers import pipeline
asr = pipeline("automatic-speech-recognition", model="openai/whisper-large-v3-turbo", device="cpu")
def ecouter(f):
    return asr({"raw": charger(f), "sampling_rate": 16000}, generate_kwargs={"language": "arabic", "task": "transcribe"})["text"].strip()
TK = re.compile(r"[\u064B-\u0652\u0670]")
def norm(t):
    t = TK.sub("", t)
    for x, y in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ى", "ي"), ("ة", "ه"), ("ث", "ت")):
        t = t.replace(x, y)
    return re.sub(r"[^\u0621-\u064A]", "", t)
def cer(r, h):
    r, h = norm(r), norm(h); d = list(range(len(h) + 1))
    for a in range(1, len(r) + 1):
        prev, d[0] = d[0], a
        for b in range(1, len(h) + 1):
            cur = d[b]; d[b] = min(d[b] + 1, d[b - 1] + 1, prev + (r[a - 1] != h[b - 1])); prev = cur
    return min(1.0, d[len(h)] / max(len(r), 1))

groupes = sorted({re.sub(r"-l\d\.wav$", "", f.name) for f in D.glob("*-l[123].wav")})
for g in groupes:
    var = g.split("-")[-2] if g.split("-")[-2] in ("v1", "v2") else "v1"
    lignes = []
    for i in (1, 2, 3):
        f = D / f"{g}-l{i}.wav"
        if not f.exists():
            continue
        h = ecouter(f)
        lignes.append({"ligne": i, "entendu": h, "ecart": round(cer(P["v1"][i - 1], h), 3)})
    tout = D / f"{g}.wav"
    if not tout.exists():
        import subprocess
        parts = [D / f"{g}-l{i}.wav" for i in (1, 2, 3) if (D / f"{g}-l{i}.wav").exists()]
        sr = sf.info(str(parts[0])).samplerate
        sf.write(str(tout), np.concatenate([np.concatenate([sf.read(str(p), dtype="float32")[0], np.zeros(int(.35 * sr), np.float32)]) for p in parts]), sr)
    res["groupes"][g] = {"lignes": lignes, "ecart_moyen": round(float(np.mean([l["ecart"] for l in lignes])), 3) if lignes else None,
                        "dialecte": dialecte(tout), "duree": round(sf.info(str(tout)).duration, 1)}
    print(g, json.dumps(res["groupes"][g], ensure_ascii=False), flush=True)

# --- calibrage
t = D / "temoin-fusha-amina.wav"
if t.exists():
    res["calibrage"]["fusha-amina"] = dialecte(t)
try:
    import voix_exemples as ve
    V = Path("vraies"); V.mkdir(exist_ok=True)
    ve.ajouter_voix_algeriennes(V, Path("modeles"), None, log=print)
    for f in sorted(V.glob("algerienne-*.wav")):
        res["calibrage"][f.stem] = dialecte(f)
        f.unlink()
except Exception as e:  # noqa
    res["erreurs"].append(f"calibrage vraies voix : {e!r}")
print("CALIBRAGE", json.dumps(res["calibrage"], ensure_ascii=False))
(D / "resultats.json").write_text(json.dumps(res, ensure_ascii=False, indent=1), encoding="utf-8")
