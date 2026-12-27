# -*- coding: utf-8 -*-
"""Essai (GitHub Actions) : le tri des voix algeriennes marche-t-il sur le vrai corpus ?"""
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "app"))
import imageio_ffmpeg  # noqa: E402
import voix_exemples as ve  # noqa: E402

voix = Path(tempfile.mkdtemp())
modeles = Path("essai-moteur-pc") / "modeles-corpus"
n = ve.ajouter_voix_algeriennes(voix, modeles, imageio_ffmpeg.get_ffmpeg_exe())
print("voix ajoutees :", n, sorted(p.name for p in voix.iterdir()))
sys.exit(0 if n >= 2 else 1)
