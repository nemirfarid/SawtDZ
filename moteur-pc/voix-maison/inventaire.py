# -*- coding: utf-8 -*-
"""Étape 1 de « notre propre voix darija » : inventaire des enregistrements algériens libres de droits.
Source : Omnilingual ASR Corpus (Meta FAIR), sous-ensemble arq_Arab, licence CC BY 4.0 (usage commercial
permis avec attribution). On lit TOUT le sous-ensemble, on mesure par locuteur la durée, la hauteur de voix
(femme/homme estimé) et la propreté, puis on garde un « vivier » de voix de femme propres pour fabriquer
une voix nouvelle (mélange de plusieurs locutrices, donc la voix d'aucune personne réelle).
Usage : python inventaire.py <sortie>"""
import io, json, sys
from collections import defaultdict
from pathlib import Path
import numpy as np, soundfile as sf
from scipy.signal import resample_poly

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import voix_exemples as ve
from huggingface_hub import HfApi, hf_hub_download

S = Path(sys.argv[1]); (S / "vivier").mkdir(parents=True, exist_ok=True)
api = HfApi()
fichiers = [f for f in api.list_repo_tree(ve.DEPOT, path_in_repo=ve.DOSSIER_CORPUS, repo_type="dataset")
            if getattr(f, "path", "").endswith(".parquet")]
print(f"{len(fichiers)} fichiers arq_Arab, {sum((f.size or 0) for f in fichiers)/1e6:.0f} Mo", flush=True)

par_loc = defaultdict(lambda: {"duree": 0.0, "n": 0, "hauteurs": [], "proprete": [], "clips": []})
total = 0.0
for f in fichiers:
    p = hf_hub_download(ve.DEPOT, f.path, repo_type="dataset", local_dir="corpus")
    for l in ve.lire_parquet(p):
        try:
            y, sr = sf.read(io.BytesIO(l["audio"]), dtype="float32", always_2d=True)
        except Exception:
            continue
        y = y.mean(axis=1)
        d = len(y) / sr
        total += d
        y16 = resample_poly(y, 16000, sr).astype(np.float32) if sr != 16000 else y
        h, pr = ve._hauteur_mediane(y16, 16000), ve._proprete(y16)
        L = par_loc[l["speaker_id"]]
        L["duree"] += d; L["n"] += 1; L["hauteurs"].append(h); L["proprete"].append(pr)
        if 5 <= d <= 14 and ve._texte_ok(l["raw_text"]):
            L["clips"].append((pr, d, l["segment_id"], l["raw_text"], l["audio"]))
    Path(p).unlink()
    print(f"  {f.path}: cumul {total/3600:.2f} h, {len(par_loc)} locuteurs", flush=True)

inv = []
for sid, L in par_loc.items():
    h = float(np.median([x for x in L["hauteurs"] if x > 0] or [0]))
    inv.append({"locuteur": sid, "minutes": round(L["duree"] / 60, 2), "extraits": L["n"], "hauteur_hz": round(h),
                "genre_estime": "femme" if 165 <= h <= 300 else ("homme" if 70 <= h < 150 else "incertain"),
                "proprete_db": round(float(np.median(L["proprete"])), 1)})
inv.sort(key=lambda x: -x["minutes"])
fem = [x for x in inv if x["genre_estime"] == "femme"]
resume = {"source": "facebook/omnilingual-asr-corpus, arq_Arab, CC BY 4.0",
          "heures_total": round(total / 3600, 2), "locuteurs": len(inv),
          "heures_femmes": round(sum(x["minutes"] for x in fem) / 60, 2), "locutrices": len(fem),
          "heures_femmes_propres(>=25dB)": round(sum(x["minutes"] for x in fem if x["proprete_db"] >= 25) / 60, 2),
          "plus_grosse_locutrice_min": fem[0]["minutes"] if fem else 0}
print(json.dumps(resume, ensure_ascii=False, indent=1), flush=True)

# vivier : les 12 locutrices les plus propres, 2 extraits chacune (on ne publie pas ces voix réelles)
viv = sorted(fem, key=lambda x: -x["proprete_db"])[:12]
meta = []
for i, x in enumerate(viv, 1):
    clips = sorted(par_loc[x["locuteur"]]["clips"], key=lambda c: -c[0])[:2]
    for j, (pr, d, seg, txt, octets) in enumerate(clips, 1):
        y, sr = sf.read(io.BytesIO(octets), dtype="float32", always_2d=True)
        nom = f"f{i:02d}-{j}.wav"
        sf.write(S / "vivier" / nom, y.mean(axis=1), sr)
        meta.append({"fichier": nom, "locuteur": x["locuteur"], "segment": seg, "texte": txt, "duree": round(d, 1)})
(S / "vivier" / "vivier.json").write_text(json.dumps(meta, ensure_ascii=False, indent=1), encoding="utf-8")
(S / "inventaire.json").write_text(json.dumps({"resume": resume, "locuteurs": inv}, ensure_ascii=False, indent=1), encoding="utf-8")
