# -*- coding: utf-8 -*-
"""Diagnostic de EL-HARRACHI-Lite : le modele est-il bien charge ? parle-t-il ?"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
import torch  # noqa: E402
from huggingface_hub import hf_hub_download  # noqa: E402

import darija_plus as dp  # noqa: E402
import voix_darija as vd  # noqa: E402
from kokoro_dz import KModel  # noqa: E402

S = Path("comparatif-darija/diag")
S.mkdir(parents=True, exist_ok=True)
d = dp.assurer_lite(vd.MODELES)
cfg = json.loads((d / "config.json").read_text(encoding="utf-8"))
print("CONFIG sans vocab :", {k: v for k, v in cfg.items() if k != "vocab"})
print("VOCAB :", json.dumps(cfg["vocab"], ensure_ascii=False))

ck = torch.load(str(d / "kokoro_arabic.pth"), map_location="cpu", weights_only=True)
print("CLES haut :", list(ck.keys()) if isinstance(ck, dict) else type(ck))
m = KModel(repo_id="x", config=str(d / "config.json"), model=str(d / "kokoro_arabic.pth")).eval()
print("KModel charge en mode strict : OK")
for key, sd in ck.items():
    break
    mod = getattr(m, key)
    r = mod.load_state_dict(sd, strict=False)
    if r.missing_keys or r.unexpected_keys:
        sd2 = {k[7:] if k.startswith("module.") else k: v for k, v in sd.items()}
        r2 = mod.load_state_dict(sd2, strict=False)
        print(f"CHARGE {key}: direct manque={len(r.missing_keys)} en trop={len(r.unexpected_keys)} ; sans 'module.' manque={len(r2.missing_keys)} en trop={len(r2.unexpected_keys)} ex={r2.missing_keys[:3]} {r2.unexpected_keys[:3]}")
    else:
        print(f"CHARGE {key}: OK ({len(sd)} tenseurs)")

# Comparaison avec Kokoro-82M d'origine (anglais)
try:
    orig_p = hf_hub_download("hexgrad/Kokoro-82M", "kokoro-v1_0.pth")
    orig = torch.load(orig_p, map_location="cpu", weights_only=True)
    for key in ck:
        a, b = ck[key], orig.get(key, {})
        diffs = []
        for k, v in a.items():
            kb = k if k in b else ("module." + k if ("module." + k) in b else k[7:])
            if kb in b and b[kb].shape == v.shape and v.is_floating_point():
                diffs.append(float((v.float() - b[kb].float()).abs().mean() / (b[kb].float().abs().mean() + 1e-9)))
        print(f"ECART avec Kokoro d'origine {key}: {len(diffs)} tenseurs comparables, ecart relatif moyen {np.mean(diffs) if diffs else -1:.4f}")
except Exception as e:  # noqa: BLE001
    print("comparaison impossible :", e)

# Controle du code : Kokoro d'origine (anglais) avec le meme chargeur
try:
    cfg_o = hf_hub_download("hexgrad/Kokoro-82M", "config.json")
    mo = KModel(repo_id="x", config=cfg_o, model=hf_hub_download("hexgrad/Kokoro-82M", "kokoro-v1_0.pth")).eval()
    vo = torch.load(hf_hub_download("hexgrad/Kokoro-82M", "voices/af_heart.pt"), map_location="cpu", weights_only=True)
    HYBRIDES = {"origine": mo}
    # hybrides : un module d'EL-HARRACHI-Lite a la fois dans Kokoro d'origine
    from kokoro_dz.model import normaliser_cles
    for key in ("decoder", "predictor", "text_encoder", "bert"):
        mh = KModel(repo_id="x", config=cfg_o, model=hf_hub_download("hexgrad/Kokoro-82M", "kokoro-v1_0.pth")).eval()
        getattr(mh, key).load_state_dict(normaliser_cles(ck[key]), strict=False)
        HYBRIDES["lite-" + key] = mh
except Exception as e:  # noqa: BLE001
    print("controle impossible :", e)
    HYBRIDES, vo = {}, None

voix = {n: torch.load(str(d / f), map_location="cpu", weights_only=True) for n, (f, _, _) in dp.VOIX_LITE.items()}
for n, v in voix.items():
    print("VOIX", n, tuple(v.shape), float(v.float().std()))

from kokoro_onnx.tokenizer import Tokenizer  # noqa: E402

tok = Tokenizer(vocab=m.vocab)
essais = {
    "anglais": (tok.phonemize("Hello everyone, today we are going to book an appointment at the hair salon.", "en-us"), "en"),
    "arabe": (tok.phonemize(dp.normaliser_darija("صباح الخير، واش راكم؟ اليوم جبتلكم صالون قريب ليكم في وهران."), "ar"), "ar"),
    "arabe-sans-accents": (tok.phonemize("صباح الخير، واش راكم؟ اليوم جبتلكم صالون قريب ليكم في وهران.", "ar").replace("ˈ", "").replace("ˌ", ""), "ar"),
}


def stats(a):
    a = np.asarray(a, dtype=np.float32)
    spec = np.abs(np.fft.rfft(a))
    f = np.fft.rfftfreq(len(a), 1 / 24000)
    bas = spec[f < 4000].sum() / max(spec.sum(), 1e-9)
    return f"rms={np.sqrt(np.mean(a ** 2)):.4f} crete={np.abs(a).max():.3f} part<4kHz={bas:.2f}"


from transformers import pipeline as hf_pipeline  # noqa: E402

asr = hf_pipeline("automatic-speech-recognition", model="openai/whisper-small", device="cpu")
for nom_v, v in voix.items():
    for nom_e, (ps, lang) in essais.items():
        if nom_v != "loubna" and nom_e != "arabe":
            continue
        n = len([c for c in ps if c in m.vocab])
        out = m(ps, v[n - 1], 1.0, return_output=True)
        a = out.audio.numpy()
        f = S / f"{nom_v}-{nom_e}.wav"
        sf.write(str(f), a, 24000)
        y16 = np.interp(np.linspace(0, len(a), int(len(a) * 16000 / 24000), endpoint=False), np.arange(len(a)), a).astype(np.float32)
        txt = asr({"raw": y16, "sampling_rate": 16000}, generate_kwargs={"language": "english" if lang == "en" else "arabic", "task": "transcribe"})["text"]
        print(f"ESSAI {nom_v}/{nom_e}: sons={ps[:80]} | {len(a)/24000:.1f}s {stats(a)} | duree par son={out.pred_dur.float().mean():.1f} | entendu: {txt}")

ps_en = essais["anglais"][0]
n = len([c for c in ps_en if c in m.vocab])
for nom_h, mh in HYBRIDES.items():
    for nom_v, vv in (("af_heart", vo), ("loubna", voix["loubna"])):
        out = mh(ps_en, vv[n - 1], 1.0, return_output=True)
        a = out.audio.numpy()
        y16 = np.interp(np.linspace(0, len(a), int(len(a) * 16000 / 24000), endpoint=False), np.arange(len(a)), a).astype(np.float32)
        txt = asr({"raw": y16, "sampling_rate": 16000}, generate_kwargs={"language": "english", "task": "transcribe"})["text"]
        print(f"CONTROLE {nom_h}/{nom_v}: {len(a)/24000:.1f}s {stats(a)} | entendu: {txt[:120]}")

# Le modele Lite avec des voix Kokoro d'origine (les voix publiees du Lite semblent abimees)
for vn in ("af_heart", "ff_siwis", "am_adam", "af_bella", "bf_emma", "am_michael"):
    try:
        vv = torch.load(hf_hub_download("hexgrad/Kokoro-82M", f"voices/{vn}.pt"), map_location="cpu", weights_only=True)
    except Exception as e:  # noqa: BLE001
        print("voix", vn, e)
        continue
    for nom_e in ("arabe", "arabe-sans-accents"):
        ps = essais[nom_e][0]
        n = len([c for c in ps if c in m.vocab])
        a = m(ps, vv[n - 1], 1.0).numpy()
        sf.write(str(S / f"lite-{vn}-{nom_e}.wav"), a, 24000)
        y16 = np.interp(np.linspace(0, len(a), int(len(a) * 16000 / 24000), endpoint=False), np.arange(len(a)), a).astype(np.float32)
        txt = asr({"raw": y16, "sampling_rate": 16000}, generate_kwargs={"language": "arabic", "task": "transcribe"})["text"]
        print(f"LITE+{vn}/{nom_e}: {len(a)/24000:.1f}s {stats(a)} | entendu: {txt[:150]}")
