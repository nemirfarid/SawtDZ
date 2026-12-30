# -*- coding: utf-8 -*-
"""Étape 2a : prépare l'entraînement. Transforme les enregistrements algériens libres (Omnilingual arq_Arab,
CC BY 4.0) en jetons Chatterbox : texte -> jetons texte, audio -> jetons de parole S3, empreinte de voix.
Rien d'audio n'est publié, seul un fichier de jetons (artefact privé) sort.
Usage : python preparer.py <sortie.pt>"""
import io, re, sys, random
from collections import defaultdict
from pathlib import Path
import numpy as np, soundfile as sf, torch, torch.nn.functional as F
from scipy.signal import resample_poly
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import voix_exemples as ve
from huggingface_hub import HfApi, hf_hub_download
from chatterbox.mtl_tts import ChatterboxMultilingualTTS

torch.set_num_threads(4)
m = ChatterboxMultilingualTTS.from_pretrained(device="cpu")
hp = m.t3.hp
TK = re.compile(r"[\u064B-\u0652\u0670]")
fichiers = [f for f in HfApi().list_repo_tree(ve.DEPOT, path_in_repo=ve.DOSSIER_CORPUS, repo_type="dataset")
            if f.path.endswith(".parquet")]
ex, par_loc = [], defaultdict(list)
for f in fichiers:
    p = hf_hub_download(ve.DEPOT, f.path, repo_type="dataset", local_dir="corpus")
    for l in ve.lire_parquet(p):
        txt = TK.sub("", l["raw_text"]).strip()
        if len(re.findall(r"[\u0621-\u064A]", txt)) < 8 or re.search(r"[A-Za-z]", txt):
            continue
        try:
            y, sr = sf.read(io.BytesIO(l["audio"]), dtype="float32", always_2d=True)
        except Exception:
            continue
        y = y.mean(axis=1); d = len(y) / sr
        if not (2.5 <= d <= float(__import__("os").environ.get("MAXDUR", "32"))):
            continue
        y16 = resample_poly(y, 16000, sr).astype(np.float32) if sr != 16000 else y
        y16 = y16 / max(1e-4, np.abs(y16).max()) * 0.9
        with torch.inference_mode():
            st, sl = m.s3gen.tokenizer.forward([y16])
            st = st[0, : int(sl[0])].long()
            tt = m.tokenizer.text_to_tokens(txt, language_id="ar")[0].long()
            emb = torch.from_numpy(m.ve.embeds_from_wavs([y16], sample_rate=16000)).mean(0)
        tt = F.pad(F.pad(tt, (1, 0), value=hp.start_text_token), (0, 1), value=hp.stop_text_token)
        sp = torch.cat([torch.tensor([hp.start_speech_token]), st, torch.tensor([hp.stop_speech_token])])
        par_loc[l["speaker_id"]].append(len(ex))
        ex.append({"loc": l["speaker_id"], "texte": tt, "parole": sp, "emb": emb, "duree": d})
    Path(p).unlink()
    print(f"{f.path}: {len(ex)} extraits gardés, {sum(e['duree'] for e in ex)/3600:.2f} h", flush=True)
random.seed(0); idx = list(range(len(ex))); random.shuffle(idx)
val = set(idx[: max(8, len(idx) // 50)])
torch.save({"ex": ex, "par_loc": dict(par_loc), "val": sorted(val)}, sys.argv[1])
print("locuteurs :", {k: len(v) for k, v in par_loc.items()})
