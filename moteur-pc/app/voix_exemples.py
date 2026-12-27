# -*- coding: utf-8 -*-
"""
Ajoute des voix de reference en darija algerienne, prises dans un corpus ouvert :
  Omnilingual ASR Corpus (Meta FAIR, 2025), sous-ensemble arq_Arab (arabe algerien),
  licence CC BY 4.0 : https://huggingface.co/datasets/facebook/omnilingual-asr-corpus
On telecharge un seul fichier du corpus (le plus petit, environ 270 Mo), puis on garde
automatiquement 5 voix de femme claires de 6 a 12 secondes, chacune avec son texte exact.
"""

import io
import re
from pathlib import Path

import numpy as np
import soundfile as sf

DEPOT = "facebook/omnilingual-asr-corpus"
DOSSIER_CORPUS = "data/arq_Arab"
NB_VOIX = 5
ATTRIBUTION = (
    "Voix « algerienne-N » : extraits du Omnilingual ASR Corpus (Meta FAIR, 2025), "
    "sous-ensemble arq_Arab (arabe algérien), licence CC BY 4.0 "
    "(https://creativecommons.org/licenses/by/4.0/). Source : "
    "https://huggingface.co/datasets/facebook/omnilingual-asr-corpus. "
    "Modifications : extrait converti en WAV mono 24 kHz, coupé à 12 s au plus.\n"
)


def _hauteur_mediane(y, sr):
    """Hauteur de voix mediane en Hz (environ 100-150 homme, 170-280 femme)."""
    import librosa

    f0 = librosa.yin(y, fmin=70, fmax=400, sr=sr, frame_length=1024)
    # on ne garde que les trames ou il y a de la voix (assez d'energie)
    rms = librosa.feature.rms(y=y, frame_length=1024, hop_length=256)[0]
    n = min(len(f0), len(rms))
    f0, rms = f0[:n], rms[:n]
    voix = rms > np.percentile(rms, 60)
    if voix.sum() < 10:
        return 0.0
    return float(np.median(f0[voix]))


def _proprete(y):
    """Ecart en dB entre les passages parles et le fond : plus c'est haut, plus c'est propre."""
    trame = 512
    n = len(y) // trame
    if n < 10:
        return 0.0
    e = np.sqrt(np.mean(y[: n * trame].reshape(n, trame) ** 2, axis=1)) + 1e-6
    return float(20 * np.log10(np.percentile(e, 95) / np.percentile(e, 10)))


def _texte_ok(t):
    if not t or re.search(r"[A-Za-z0-9٠-٩]", t):
        return False
    return len(re.findall(r"[\u0621-\u064A]", t)) >= 15


def _decoder(octets, ffmpeg=None):
    """Decode le son d'une ligne du corpus (WAV/FLAC directement, sinon via ffmpeg : MP3, OGG, OPUS...)."""
    try:
        return sf.read(io.BytesIO(octets), dtype="float32")
    except Exception:
        if not ffmpeg:
            raise
    import subprocess

    r = subprocess.run(
        [ffmpeg, "-hide_banner", "-loglevel", "error", "-i", "pipe:0", "-ac", "1", "-ar", "16000", "-f", "f32le", "pipe:1"],
        input=octets, capture_output=True, check=True,
    )
    return np.frombuffer(r.stdout, dtype=np.float32).copy(), 16000


def choisir_voix(table, log=print, nb=NB_VOIX, souple=False, ffmpeg=None):
    """table : liste de dicts (audio bytes, raw_text, speaker_id, segment_id, duree)."""
    import librosa

    candidats = []
    vus = set()
    rejets = {"texte": 0, "son illisible": 0, "duree": 0, "voix d'homme ou trop aigue": 0}
    erreur_exemple = None
    dmin, dmax = (5.0, 14.0) if souple else (6.0, 12.5)
    for ligne in table:
        duree = ligne.get("duree")
        if duree and not (dmin <= duree <= dmax):
            rejets["duree"] += 1
            continue
        if not _texte_ok(ligne.get("raw_text", "")):
            rejets["texte"] += 1
            continue
        try:
            y, sr = _decoder(ligne["audio"], ffmpeg)
        except Exception as e:
            rejets["son illisible"] += 1
            erreur_exemple = erreur_exemple or f"{type(e).__name__}: {e}"[:200]
            continue
        if y.ndim > 1:
            y = y.mean(axis=1)
        duree = len(y) / sr if sr else 0
        ligne["duree"] = duree
        if not (dmin <= duree <= dmax):
            rejets["duree"] += 1
            continue
        y16 = librosa.resample(y, orig_sr=sr, target_sr=16000) if sr != 16000 else y
        h = _hauteur_mediane(y16, 16000)
        if not ((160 if souple else 170) <= h <= 300):  # voix de femme adulte
            rejets["voix d'homme ou trop aigue"] += 1
            continue
        p = _proprete(y16)
        candidats.append((p, h, ligne, y, sr))
    log(f"  {len(candidats)} voix de femme trouvees sur {len(table)} extraits, je garde les plus claires (une par personne).")
    log("  Ecartes : " + ", ".join(f"{k} {v}" for k, v in rejets.items()))
    if erreur_exemple:
        log(f"  Exemple de son illisible : {erreur_exemple}")
    candidats.sort(key=lambda c: c[0], reverse=True)
    choisies = []
    for p, h, ligne, y, sr in candidats:
        if ligne["speaker_id"] in vus:
            continue
        vus.add(ligne["speaker_id"])
        choisies.append((p, h, ligne, y, sr))
        if len(choisies) >= nb:
            break
    return choisies


def lire_parquet(chemin):
    import pyarrow.parquet as pq

    pf = pq.ParquetFile(str(chemin))
    noms = pf.schema_arrow.names
    col_duree = next((c for c in ("duration (s)", "duration", "duration_s", "audio_duration") if c in noms), None)
    col_texte = next((c for c in ("raw_text", "text", "transcription", "sentence") if c in noms), "raw_text")
    col_loc = next((c for c in ("speaker_id", "speaker", "client_id") if c in noms), None)
    col_seg = next((c for c in ("segment_id", "id", "utt_id") if c in noms), None)
    lignes = []
    for lot in pf.iter_batches(batch_size=256, columns=[c for c in ["audio", col_texte, col_loc, col_seg, col_duree] if c]):
        d = lot.to_pydict()
        for i in range(len(d[col_texte])):
            a = d["audio"][i]
            octets = a.get("bytes") if isinstance(a, dict) else a
            if not octets:
                continue
            duree = d[col_duree][i] if col_duree else None
            lignes.append({
                "audio": octets,
                "raw_text": (d[col_texte][i] or "").strip(),
                "speaker_id": str(d[col_loc][i]) if col_loc else f"x{len(lignes)}",
                "segment_id": str(d[col_seg][i]) if col_seg else str(len(lignes)),
                "duree": float(duree) if duree else None,
            })
    return lignes


def telecharger_corpus(dossier_modeles, log=print):
    from huggingface_hub import HfApi, hf_hub_download

    api = HfApi()
    fichiers = [
        f for f in api.list_repo_tree(DEPOT, path_in_repo=DOSSIER_CORPUS, repo_type="dataset")
        if getattr(f, "path", "").endswith(".parquet")
    ]
    if not fichiers:
        raise RuntimeError("Aucun fichier arq_Arab trouve dans le corpus.")
    petit = min(fichiers, key=lambda f: getattr(f, "size", 0) or 0)
    log(f"Telechargement des voix algeriennes ({(petit.size or 0) / 1e6:.0f} Mo, une seule fois)...")
    return Path(hf_hub_download(DEPOT, petit.path, repo_type="dataset", local_dir=str(Path(dossier_modeles) / "corpus-algerien")))


def ajouter_voix_algeriennes(dossier_voix, dossier_modeles, ffmpeg, log=print, parquet=None):
    import subprocess
    import tempfile

    dossier_voix = Path(dossier_voix)
    if any(dossier_voix.glob("algerienne-*.wav")):
        return 0
    parquet = parquet or telecharger_corpus(dossier_modeles, log)
    log("Je choisis des voix de femme claires dans le corpus (1 a 3 minutes)...")
    table = lire_parquet(parquet)
    log(f"  Colonnes du corpus : {', '.join(__import__('pyarrow.parquet', fromlist=['x']).ParquetFile(str(parquet)).schema_arrow.names)}")
    choisies = choisir_voix(table, log=log, ffmpeg=ffmpeg)
    if len(choisies) < 2:
        choisies = choisir_voix(table, log=log, souple=True, ffmpeg=ffmpeg)
    sources = [ATTRIBUTION]
    for n, (p, h, ligne, y, sr) in enumerate(choisies, start=1):
        nom = f"algerienne-{n}"
        brut = Path(tempfile.mkdtemp(prefix="voixdz_corpus_")) / "brut.wav"
        sf.write(str(brut), y, sr)
        subprocess.run(
            [ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", str(brut),
             "-t", "12", "-ac", "1", "-ar", "24000", str(dossier_voix / f"{nom}.wav")],
            check=True,
        )
        (dossier_voix / f"{nom}.txt").write_text(ligne["raw_text"], encoding="utf-8")
        sources.append(f"- {nom} : locuteur {ligne['speaker_id']}, segment {ligne['segment_id']}, "
                       f"{ligne['duree'] or 0:.1f} s, hauteur {h:.0f} Hz, proprete {p:.0f} dB")
    (dossier_voix / "SOURCES-voix-algeriennes.txt").write_text("\n".join(sources) + "\n", encoding="utf-8")
    log(f"{len(choisies)} voix algeriennes ajoutees dans le dossier voix.")
    if choisies:
        try:  # le gros fichier du corpus ne sert plus : on libere la place
            if "corpus-algerien" in str(parquet):
                Path(parquet).unlink()
        except Exception:
            pass
    return len(choisies)
