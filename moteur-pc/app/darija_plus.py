# -*- coding: utf-8 -*-
"""
Voix darija algeriennes supplementaires pour SawtDZ PC (decembre 2026).

1. EL-HARRACHI (algerian-nlp, licence Apache 2.0) : F5-TTS affine sur ~399 h de darija
   algerienne (podcast, contes, folklore). Clone n'importe quelle voix de reference,
   comme KasbahTTS. Le fichier publie pese 3,5 Go : au premier lancement on n'en garde
   que la partie utile, en demi-precision (~0,7 Go), et on efface le reste.

2. EL-HARRACHI-Lite (algerian-nlp, licence Apache 2.0) : petit modele Kokoro 82M avec
   3 voix darija fixes (kahwa, rawi, loubna). Pas de clonage, mais tres rapide sur un
   simple processeur : c'est la voix darija pour les longs textes.

Les deux modeles se telechargent une seule fois depuis Hugging Face, puis tout tourne
sur le PC (aucune donnee envoyee ailleurs).
"""
from __future__ import annotations

import re
import shutil
from pathlib import Path

import numpy as np

DEPOT_HARRACHI = "algerian-nlp/EL-HARRACHI"
DEPOT_LITE = "algerian-nlp/EL-HARRACHI-Lite"

# Reglages du reseau EL-HARRACHI (fiche du modele, F5TTS_Base_8_18.yaml)
CONFIG_HARRACHI = dict(
    dim=1024, depth=22, heads=18, ff_mult=2, text_dim=512,
    text_mask_padding=False, conv_layers=8, pe_attn_head=1,
)

# Voix fixes du modele rapide : nom -> (fichier, vitesse conseillee, description)
VOIX_LITE = {
    "loubna": ("voices/loubna.pt", 1.00, "femme, conteuse naturelle"),
    "kahwa": ("voices/kahwa.pt", 1.08, "homme, ton de podcast energique"),
    "rawi": ("voices/rawi.pt", 0.88, "homme, narrateur pose"),
}
PREFIXE_LITE = "dz:"  # identifiant des voix rapides dans l'API : dz:loubna, dz:kahwa, dz:rawi

_FR_TAG_RE = re.compile(r"\[\s*(?:French|FR)\s*:\s*(.*?)\]", re.IGNORECASE)
_BRACKET_RE = re.compile(r"\[.*?\]|<.*?>|\(.*?\)")
_NOISE_CHARS = re.compile(r"[*#@~_^&%$+=/\\|{}\[\]`\"«»]")


def normaliser_darija(texte: str) -> str:
    """Nettoyage conseille par la fiche d'EL-HARRACHI."""
    texte = _FR_TAG_RE.sub(r"\1", texte)
    texte = _BRACKET_RE.sub("", texte)
    texte = _NOISE_CHARS.sub("", texte)
    texte = texte.replace("ـ", "")
    texte = texte.replace("إ", "ا").replace("أ", "ا").replace("آ", "ا")
    texte = texte.replace("ى", "ي")
    return " ".join(texte.split()).strip()


# ---------------------------------------------------------------- EL-HARRACHI (clonage)


def assurer_harrachi(modeles: Path, log=print) -> dict:
    """Telecharge EL-HARRACHI une fois et garde seulement les poids utiles (demi-precision)."""
    from huggingface_hub import hf_hub_download

    dossier = Path(modeles) / "el-harrachi"
    dossier.mkdir(parents=True, exist_ok=True)
    ckpt = dossier / "el_harrachi_ema_fp16.safetensors"
    vocab = dossier / "vocab.txt"
    if not vocab.exists():
        hf_hub_download(DEPOT_HARRACHI, "vocab.txt", local_dir=str(dossier))
    if ckpt.exists():
        return {"ckpt": ckpt, "vocab": vocab}

    import torch
    from safetensors.torch import save_file

    log("Telechargement d'EL-HARRACHI (3,5 Go, une seule fois, patiente)...")
    brut = Path(hf_hub_download(DEPOT_HARRACHI, "model_last.pt", local_dir=str(dossier)))
    log("Allegement du modele (on garde ~0,7 Go)...")
    etat = torch.load(str(brut), map_location="cpu", weights_only=True, mmap=True)
    ema = etat.get("ema_model_state_dict", etat)
    poids = {}
    for k, v in ema.items():
        if k in ("initted", "step") or not torch.is_tensor(v):
            continue
        if k.startswith("ema_model.mel_spec.") or k.startswith("mel_spec."):
            continue
        poids[k] = (v.half() if v.is_floating_point() else v).contiguous()
    tmp = ckpt.with_suffix(".tmp")
    save_file(poids, str(tmp))
    tmp.replace(ckpt)
    del etat, ema, poids
    try:
        brut.unlink()
        shutil.rmtree(dossier / ".cache", ignore_errors=True)
    except OSError:
        pass
    log("EL-HARRACHI pret.")
    return {"ckpt": ckpt, "vocab": vocab}


def charger_harrachi(modeles: Path, log=print):
    from f5_tts.infer.utils_infer import load_model
    from f5_tts.model import DiT

    ch = assurer_harrachi(modeles, log)
    return load_model(DiT, CONFIG_HARRACHI, str(ch["ckpt"]), vocab_file=str(ch["vocab"]))


# ---------------------------------------------------------------- EL-HARRACHI-Lite (rapide)

_lite = {}


def assurer_lite(modeles: Path, log=print) -> Path:
    from huggingface_hub import hf_hub_download

    dossier = Path(modeles) / "el-harrachi-lite"
    fichiers = ["config.json", "kokoro_arabic.pth"] + [f for f, _, _ in VOIX_LITE.values()]
    for f in fichiers:
        if not (dossier / f).exists():
            log(f"Telechargement de la voix darija rapide : {f} (une seule fois)...")
            hf_hub_download(DEPOT_LITE, f, local_dir=str(dossier))
    return dossier


class DarijaRapide:
    """Voix darija rapide (Kokoro 82M algerien). Texte en lettres arabes, sans clonage."""

    def __init__(self, modeles: Path, log=print, device=None):
        import torch

        from kokoro_dz import KModel

        self.dossier = assurer_lite(modeles, log)
        self.device = device or ("cuda" if torch.cuda.is_available() else "cpu")
        self.modele = KModel(
            repo_id=DEPOT_LITE,
            config=str(self.dossier / "config.json"),
            model=str(self.dossier / "kokoro_arabic.pth"),
        ).to(self.device).eval()
        # Sons pharyngaux places dans des cases libres du vocabulaire (fiche du modele)
        self.modele.vocab.setdefault("ʕ", 7)
        self.modele.vocab.setdefault("ħ", 8)
        self.voix = {
            nom: torch.load(str(self.dossier / f), map_location=self.device, weights_only=True)
            for nom, (f, _, _) in VOIX_LITE.items()
        }
        self._phon = None

    def phonemes(self, texte: str) -> str:
        """Lettres arabes -> sons (API), avec espeak-ng arabe (fourni avec kokoro-onnx)."""
        if self._phon is None:
            from kokoro_onnx.tokenizer import Tokenizer

            self._phon = Tokenizer(vocab=self.modele.vocab)
        return self._phon.phonemize(normaliser_darija(texte), lang="ar")

    def dire(self, texte: str, voix: str = "loubna", vitesse: float | None = None, phonemes: str | None = None):
        """Renvoie (audio float32, 24000)."""
        import torch

        voix = voix.removeprefix(PREFIXE_LITE)
        if voix not in self.voix:
            raise ValueError(f"Voix darija rapide inconnue : {voix}")
        if vitesse is None:
            vitesse = VOIX_LITE[voix][1]
        morceaux = []
        silence = np.zeros(int(0.18 * 24000), dtype=np.float32)
        for phrase in _decouper(texte):
            ps = phonemes if phonemes is not None else self.phonemes(phrase)
            for bout in _couper_phonemes(ps, 500):
                if not bout.strip():
                    continue
                n = len([c for c in bout if c in self.modele.vocab])
                if n == 0:
                    continue
                ref = self.voix[voix][min(n, len(self.voix[voix])) - 1]
                with torch.no_grad():
                    audio = self.modele(bout, ref, float(vitesse))
                morceaux += [audio.numpy().astype(np.float32), silence]
            if phonemes is not None:
                break
        if not morceaux:
            raise ValueError("Rien a lire dans ce texte (lettres arabes attendues).")
        return np.concatenate(morceaux[:-1]), 24000


def _decouper(texte: str):
    """Une phrase a la fois (le modele lit au plus ~500 sons d'un coup)."""
    bouts = re.split(r"(?<=[\.\!\?؟!\n…])\s+", texte.strip())
    return [b for b in (x.strip() for x in bouts) if b]


def _couper_phonemes(ps: str, limite: int):
    if len(ps) <= limite:
        return [ps]
    mots, bouts, cur = ps.split(" "), [], ""
    for m in mots:
        if len(cur) + len(m) + 1 > limite and cur:
            bouts.append(cur)
            cur = m
        else:
            cur = f"{cur} {m}".strip()
    if cur:
        bouts.append(cur)
    return bouts
