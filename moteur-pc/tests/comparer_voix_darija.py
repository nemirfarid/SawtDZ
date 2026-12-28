# -*- coding: utf-8 -*-
"""
Comparatif des voix darija algeriennes (GitHub Actions).

Pour chaque modele, on lit les memes phrases de darija, puis l'outil d'ecoute Whisper
reecrit ce qu'il entend : plus le texte reecrit est proche du texte demande, plus la
voix est comprehensible (taux d'erreur sur les lettres, CER). On mesure aussi la vitesse.

Usage : python comparer_voix_darija.py <famille>
  famille = kasbah | habibi-alg | el-harrachi | lite
"""
import json
import re
import sys
import time
import unicodedata
from pathlib import Path

ICI = Path(__file__).resolve().parent
sys.path.insert(0, str(ICI.parent / "app"))
FAMILLE = sys.argv[1] if len(sys.argv) > 1 else "lite"
SORTIE = Path("comparatif-darija") / FAMILLE
SORTIE.mkdir(parents=True, exist_ok=True)

import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
import torch  # noqa: E402
import voix_darija as vd  # noqa: E402
import darija_plus as dp  # noqa: E402

torch.set_num_threads(max(1, torch.get_num_threads()))

PHRASES = [
    "صباح الخير، واش راكم؟ اليوم جبتلكم صالون قريب ليكم في وهران.",
    "بيوتيزي تخليك تحجزي موعدك عند الكوافورة في دقيقة، بلا ما تعيطي.",
    "خويا، هاد الشي مليح بزاف، جربو وقولولي واش رايكم.",
    "الخلاص في البلاصة، كاش، والمواعيد كامل في التليفون تاعك.",
]

_DIACR = re.compile(r"[\u064B-\u0652\u0670\u0640]")


def norm(t):
    t = unicodedata.normalize("NFKC", t)
    t = _DIACR.sub("", t)
    t = t.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ى", "ي").replace("ة", "ه")
    t = re.sub(r"[^\u0621-\u064A ]", " ", t)
    return " ".join(t.split())


def cer(ref, hyp):
    r, h = norm(ref).replace(" ", ""), norm(hyp).replace(" ", "")
    if not r:
        return 1.0
    d = list(range(len(h) + 1))
    for i in range(1, len(r) + 1):
        prev, d[0] = d[0], i
        for j in range(1, len(h) + 1):
            cur = d[j]
            d[j] = min(d[j] + 1, d[j - 1] + 1, prev + (r[i - 1] != h[j - 1]))
            prev = cur
    return min(1.0, d[len(h)] / len(r))


resultats = []


def noter(nom, i, audio, sr, secondes, texte):
    f = SORTIE / f"{nom}-{i + 1}.wav"
    sf.write(str(f), np.asarray(audio, dtype=np.float32), sr)
    try:
        vd.vers_mp3(f, f.with_suffix(".mp3"))
    except Exception as e:  # noqa: BLE001
        print("mp3 :", e)
    duree = len(audio) / sr
    entendu = vd.transcrire(str(f))
    c = cer(texte, entendu)
    resultats.append(dict(modele=nom, phrase=i + 1, duree_s=round(duree, 2), calcul_s=round(secondes, 1),
                          rtf=round(secondes / max(duree, 0.01), 2), cer=round(c, 3), entendu=entendu))
    print(f"[{nom} #{i + 1}] {duree:.1f} s audio en {secondes:.0f} s, CER {c:.2f} :: {entendu}", flush=True)


def references():
    import voix_exemples as ve

    ve.ajouter_voix_algeriennes(vd.VOIX, vd.MODELES, vd.FFMPEG, log=print)
    refs = sorted(vd.VOIX.glob("algerienne-*.wav"))[:1]
    sortie = []
    for r in refs:
        ref24 = SORTIE / f"reference-{r.stem}.wav"
        vd.vers_wav(r, ref24)
        txt = vd.transcrire(str(ref24))
        print("reference", r.name, "::", txt)
        sortie.append((r.stem, ref24, txt))
    return sortie


def f5(nom, mdl):
    from f5_tts.infer.utils_infer import preprocess_ref_audio_text
    from habibi_tts.infer.utils_infer import infer_process

    voc = vd.vocoder()
    for stem, ref24, txt in references():
        ref_audio, ref_txt = preprocess_ref_audio_text(str(ref24), txt)
        for i, p in enumerate(PHRASES):
            torch.manual_seed(7)
            t = time.time()
            texte = dp.normaliser_darija(p) if nom == "el-harrachi" else p
            wave, sr, _ = infer_process(ref_audio, ref_txt, texte, mdl, voc, nfe_step=32, speed=1.0)
            noter(f"{nom}", i, wave, sr, time.time() - t, p)


CARTE = [("گ", "ɡ"), ("ڤ", "v"), ("پ", "p"), ("ع", "ʕ"), ("ح", "ħ"), ("خ", "x"), ("ش", "ʃ"), ("ج", "ʒ")]
REGLES = {
    "ا": "aː", "ب": "b", "ت": "t", "ث": "t", "ج": "ʒ", "ح": "ħ", "خ": "χ", "د": "d", "ذ": "d", "ر": "r",
    "ز": "z", "س": "s", "ش": "ʃ", "ص": "s", "ض": "d", "ط": "t", "ظ": "d", "ع": "ʕ", "غ": "ʁ", "ف": "f",
    "ق": "q", "ك": "k", "ل": "l", "م": "m", "ن": "n", "ه": "h", "ة": "a", "ى": "a", "ء": "ʔ", "ئ": "j",
    "ؤ": "w", "ڤ": "v", "گ": "ɡ", "پ": "p", "أ": "a", "إ": "i", "آ": "aː", "َ": "a", "ُ": "u", "ِ": "i",
    "،": ",", "؟": "?", ".": ".", "!": "!", " ": " ", ",": ",", "?": "?",
}


def regles(texte):
    out, mots = [], dp.normaliser_darija(texte).split(" ")
    for m in mots:
        s = ""
        for k, ch in enumerate(m):
            if ch in "وي":
                voy = 0 < k < len(m) - 1 or k == len(m) - 1
                s += ("uː" if ch == "و" else "iː") if voy and k > 0 else ("w" if ch == "و" else "j")
            elif ch == "ّ" and s:
                s += s[-1]
            else:
                s += REGLES.get(ch, "")
        out.append(s)
    return " ".join(out)


def lite():
    m = dp.DarijaRapide(vd.MODELES)
    cfg = json.loads((m.dossier / "config.json").read_text(encoding="utf-8"))
    (SORTIE / "vocabulaire.txt").write_text(" ".join(sorted(cfg["vocab"])), encoding="utf-8")
    print("vocabulaire :", len(cfg["vocab"]), "symboles")
    for i, p in enumerate(PHRASES):
        print("sons espeak :", m.phonemes(p))
        print("sons regles :", regles(p))
    for voix in dp.VOIX_LITE:
        for variante in ("espeak", "regles", "carte"):
            if variante != "espeak" and voix != "loubna":
                continue
            for i, p in enumerate(PHRASES):
                if variante == "espeak":
                    ps = None
                elif variante == "regles":
                    ps = regles(p)
                else:
                    ps = p
                    for a, b in CARTE:
                        ps = ps.replace(a, b)
                t = time.time()
                audio, sr = m.dire(p, voix=voix, phonemes=ps)
                noter(f"lite-{voix}-{variante}", i, audio, sr, time.time() - t, p)


def lister_depots():
    from huggingface_hub import HfApi

    api = HfApi()
    for d in ("algerian-nlp/EL-HARRACHI", "algerian-nlp/EL-HARRACHI-Lite", "algerian-nlp/Hadra-TTS-kokoro",
              "algerian-nlp/Hadra-TTS-f5", "samifalouti/TassiliTTS", "MenaVoice/KasbahTTS-V0"):
        try:
            info = api.model_info(d, files_metadata=True)
            print("DEPOT", d, info.last_modified, [(s.rfilename, s.size, (s.lfs or {}).get("sha256") if isinstance(s.lfs, dict) else getattr(s.lfs, "sha256", None)) for s in info.siblings])
        except Exception as e:  # noqa: BLE001
            print("DEPOT", d, "erreur", e)


if FAMILLE == "lite":
    lister_depots()
    lite()
elif FAMILLE == "el-harrachi":
    f5("el-harrachi", dp.charger_harrachi(vd.MODELES))
elif FAMILLE == "kasbah":
    f5("kasbah", vd.modele("KasbahTTS (darija algérienne)"))
elif FAMILLE == "habibi-alg":
    f5("habibi-alg", vd.modele("Habibi ALG (algérien, 2e modèle)"))

(SORTIE / "resultats.json").write_text(json.dumps(resultats, ensure_ascii=False, indent=1), encoding="utf-8")
par = {}
for r in resultats:
    par.setdefault(r["modele"], []).append(r)
print("\nRESUME")
for k, v in par.items():
    print(f"{k:32s} CER moyen {np.mean([x['cer'] for x in v]):.3f}  RTF moyen {np.mean([x['rtf'] for x in v]):.2f}")
