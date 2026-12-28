"""Copie du code du modele Kokoro (hexgrad/kokoro 0.9.4, licence Apache 2.0, voir LICENSE).

Seul le modele est garde (pas le KPipeline anglais) : SawtDZ PC l'utilise pour la voix
darija rapide EL-HARRACHI-Lite (algerian-nlp, Apache 2.0), sans installer misaki ni spacy.
"""
from .model import KModel

__all__ = ["KModel"]
