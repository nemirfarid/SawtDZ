# -*- coding: utf-8 -*-
"""
SawtDZ PC : le moteur de voix de SawtDZ, sur ce PC.

L'appli SawtDZ du telephone envoie le texte ici par le Wi-Fi de la maison, ce PC
fabrique la voix avec des modeles libres (darija : KasbahTTS, EL-HARRACHI,
Habibi ALG ; arabe d'ecole : Habibi MSA ; francais/anglais : Kokoro)
et renvoie le son. Rien ne passe par Internet une fois les modeles telecharges.

Adresses :
  /                 la page de l'outil (navigateur du PC ou du telephone)
  /sawt/v1/etat     ce que le moteur sait faire (voix, modeles), pour l'appli
  /sawt/v1/parler   fabrique une phrase et renvoie un WAV (24 kHz, mono, 16 bits)
"""

import os
import re
import subprocess
import sys
import tempfile
import threading
import time
from pathlib import Path

import numpy as np
import soundfile as sf
import torch

import voix_darija as vd

VERSION = "1.0"
PORT = int(os.environ.get("VOIX_PORT", "7860"))

# Identifiants courts utilises par l'appli -> nom du modele dans voix_darija.
MODELES_API = {
    "darija": vd.MODELE_DEFAUT,
    "alg": "Habibi ALG (algérien, 2e modèle)",
    "harrachi": "EL-HARRACHI (darija algérienne, 399 h)",
    "msa": vd.MODELE_NIBRAS,
}

LIBELLES_MODELES = {
    "darija": "Darija algérienne (KasbahTTS)",
    "alg": "Algérien, 2e modèle (Habibi ALG)",
    "harrachi": "Darija algérienne HD (EL-HARRACHI)",
    "msa": "Arabe standard d'école (Habibi MSA)",
    "fr": "Français (Kokoro)",
    "en": "Anglais (Kokoro)",
}

# Francais et anglais : Kokoro 82M (licence Apache 2.0), rapide meme sans carte graphique.
KOKORO_DOSSIER = vd.MODELES / "kokoro"
KOKORO_FICHIERS = {
    "kokoro-v1.0.onnx": "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/kokoro-v1.0.onnx",
    "voices-v1.0.bin": "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/voices-v1.0.bin",
}
# id Kokoro -> (nom affiche, langue, code espeak)
KOKORO_VOIX = {
    "ff_siwis": ("Française (femme)", "fr", "fr-fr"),
    "af_heart": ("Américaine (femme, chaleureuse)", "en", "en-us"),
    "af_bella": ("Américaine (femme, vive)", "en", "en-us"),
    "bf_emma": ("Britannique (femme)", "en", "en-gb"),
    "bf_isabella": ("Britannique (femme, douce)", "en", "en-gb"),
    "am_michael": ("Américain (homme)", "en", "en-us"),
    "bm_george": ("Britannique (homme)", "en", "en-gb"),
}
_kokoro = None


def assurer_kokoro():
    import urllib.request

    KOKORO_DOSSIER.mkdir(parents=True, exist_ok=True)
    for nom, url in KOKORO_FICHIERS.items():
        dest = KOKORO_DOSSIER / nom
        if dest.exists() and dest.stat().st_size > 1_000_000:
            continue
        vd.log(f"Telechargement de la voix francais/anglais : {nom} (une seule fois)...")
        tmp = dest.with_suffix(".part")
        urllib.request.urlretrieve(url, str(tmp))
        tmp.replace(dest)
    return KOKORO_DOSSIER


def kokoro():
    global _kokoro
    if _kokoro is None:
        from kokoro_onnx import Kokoro

        d = assurer_kokoro()
        _kokoro = Kokoro(str(d / "kokoro-v1.0.onnx"), str(d / "voices-v1.0.bin"))
    return _kokoro


def kokoro_pret():
    return all((KOKORO_DOSSIER / n).exists() for n in KOKORO_FICHIERS)
TACHKIL = re.compile(r"[\u064B-\u0652\u0670]")

_verrou = threading.Lock()
_refs = {}  # (voix, date du fichier) -> (audio pretraite, texte)
_occupe = {"depuis": None, "texte": ""}


def _role_suggere(nom):
    n = nom.lower()
    if "maitresse" in n or "maîtresse" in n:
        return "maitresse"
    if "salma" in n:
        return "salma"
    if "amine" in n:
        return "amine"
    return "darija"


def etat():
    voix = []
    for nom in vd.voix_disponibles():
        voix.append({
            "id": nom,
            "nom": Path(nom).stem.replace("-", " "),
            "type": "reference",
            "langues": ["ar"],
            "role": _role_suggere(nom),
            "texte_ref": bool(vd.lire_texte_ref(nom)),
        })
    for cle, (nom, langue, _) in KOKORO_VOIX.items():
        voix.append({
            "id": f"kokoro:{cle}",
            "nom": nom,
            "type": "kokoro",
            "langues": [langue],
            "role": "maitresse" if "femme" in nom else "narrateur",
            "texte_ref": True,
        })
    modeles = []
    for cle, nom in MODELES_API.items():
        info = vd.MODELES_VOIX[nom]
        pret = all((info["dossier"] / rel).exists() for rel in info["fichiers"].values())
        modeles.append({"id": cle, "nom": LIBELLES_MODELES[cle], "pret": pret, "langue": "ar"})
    for cle in ("fr", "en"):
        modeles.append({"id": cle, "nom": LIBELLES_MODELES[cle], "pret": kokoro_pret(), "langue": cle})
    return {
        "moteur": "SawtDZ PC",
        "adresses": [f"{a}:{PORT}" for a in adresses_wifi()],
        "version": VERSION,
        "appareil": "carte graphique" if torch.cuda.is_available() else "processeur",
        "occupe": _occupe["depuis"] is not None,
        "voix": voix,
        "modeles": modeles,
    }


def _reference(nom_voix):
    chemin = vd.VOIX / nom_voix
    if not nom_voix or "/" in nom_voix or "\\" in nom_voix or not chemin.exists():
        raise ValueError(f"Voix introuvable sur le PC : {nom_voix}")
    cle = (nom_voix, chemin.stat().st_mtime)
    if cle in _refs:
        return _refs[cle]
    tmp = Path(tempfile.mkdtemp(prefix="sawtdz_ref_")) / "reference.wav"
    vd.vers_wav(chemin, tmp)
    texte_ref = vd.lire_texte_ref(nom_voix)
    if not texte_ref:
        vd.log(f"J'ecris ce que dit la voix {nom_voix} (une seule fois)...")
        texte_ref = vd.transcrire(str(tmp))
        vd.texte_ref_fichier(nom_voix).write_text(texte_ref, encoding="utf-8")
    from f5_tts.infer.utils_infer import preprocess_ref_audio_text

    _refs[cle] = preprocess_ref_audio_text(str(tmp), texte_ref, show_info=vd.log)
    return _refs[cle]


def changer_hauteur(wave, sr, facteur):
    """Voix plus aigue (enfant) ou plus grave, sans changer la duree."""
    if abs(facteur - 1.0) < 0.01:
        return wave
    tmp = Path(tempfile.mkdtemp(prefix="sawtdz_h_"))
    a, b = tmp / "a.wav", tmp / "b.wav"
    sf.write(str(a), wave, sr)
    tempo = 1.0 / facteur
    filtres = [f"asetrate={int(sr * facteur)}", f"aresample={sr}"]
    while tempo < 0.5:
        filtres.append("atempo=0.5")
        tempo /= 0.5
    while tempo > 2.0:
        filtres.append("atempo=2.0")
        tempo /= 2.0
    filtres.append(f"atempo={tempo:.5f}")
    subprocess.run(
        [vd.FFMPEG, "-hide_banner", "-loglevel", "error", "-y", "-i", str(a), "-af", ",".join(filtres), "-ar", str(sr), str(b)],
        check=True,
    )
    y, _ = sf.read(str(b), dtype="float32")
    return y


def parler(texte, voix, modele="darija", vitesse=1.0, qualite="normale", graine=-1,
           sans_voyelles=False, hauteur=1.0):
    texte = (texte or "").strip()
    if not texte:
        raise ValueError("Le texte est vide.")
    if len(texte) > 600:
        raise ValueError("Phrase trop longue (600 caractères au plus). Coupe-la en plusieurs lignes.")
    if modele not in MODELES_API and modele not in ("fr", "en"):
        raise ValueError(f"Modèle inconnu : {modele} (darija, harrachi, alg, msa, fr ou en).")
    if sans_voyelles:
        texte = TACHKIL.sub("", texte)
    vitesse = min(1.5, max(0.6, float(vitesse)))
    hauteur = min(2.0, max(0.6, float(hauteur)))

    with _verrou:
        _occupe.update(depuis=time.time(), texte=texte[:60])
        try:
            if modele in ("fr", "en"):
                return _parler_kokoro(texte, voix, modele, vitesse, hauteur)
            from habibi_tts.infer.utils_infer import infer_process

            ref_audio, ref_texte = _reference(voix)
            mdl = vd.modele(MODELES_API[modele])
            voc = vd.vocoder()
            graine = int(graine) if graine is not None and int(graine) >= 0 else int(np.random.randint(0, 2**31 - 1))
            torch.manual_seed(graine)
            nfe = 16 if str(qualite).startswith("rapide") else 32
            debut = time.time()
            wave, sr, _ = infer_process(
                ref_audio, ref_texte, vd.preparer_texte(MODELES_API[modele], texte), mdl, voc,
                nfe_step=nfe, speed=vitesse, show_info=lambda *a, **k: None,
            )
            wave = np.asarray(wave, dtype=np.float32)
            wave = changer_hauteur(wave, sr, hauteur)
            vd.log(f"[appli] {voix} / {modele} : {len(wave) / sr:.1f} s de voix en {time.time() - debut:.0f} s")
            return wave, sr, graine
        finally:
            _occupe.update(depuis=None, texte="")


def _parler_kokoro(texte, voix, modele, vitesse, hauteur):
    cle = voix.split(":", 1)[1] if voix.startswith("kokoro:") else voix
    if cle not in KOKORO_VOIX:
        # Voix de reference choisie pour le francais/anglais : on prend la voix de femme par defaut.
        cle = "ff_siwis" if modele == "fr" else "af_heart"
    _, langue_voix, code = KOKORO_VOIX[cle]
    if langue_voix != modele:
        code = "fr-fr" if modele == "fr" else "en-us"
    debut = time.time()
    wave, sr = kokoro().create(texte, voice=cle, speed=vitesse, lang=code)
    wave = changer_hauteur(np.asarray(wave, dtype=np.float32), sr, hauteur)
    vd.log(f"[appli] {cle} / {modele} : {len(wave) / sr:.1f} s de voix en {time.time() - debut:.0f} s")
    return wave, sr, 0


def wav_bytes(wave, sr):
    import io

    buf = io.BytesIO()
    sf.write(buf, np.clip(wave, -1.0, 1.0), sr, format="WAV", subtype="PCM_16")
    return buf.getvalue()


def adresses_wifi():
    """Adresses IPv4 du PC sur le reseau local, la plus probable (Wi-Fi de la maison) en premier."""
    import socket

    trouvees = []
    ip = vd.ip_locale()
    if ip:
        trouvees.append(ip)
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            trouvees.append(info[4][0])
    except Exception:
        pass
    propres = []
    for a in trouvees:
        if a.startswith(("127.", "0.", "169.254.")) or a in propres:
            continue
        propres.append(a)

    def rang(a):
        if a.startswith("192.168."):
            return 0
        if a.startswith("10."):
            return 1
        return 2  # 172.x : souvent une carte virtuelle (WSL, VirtualBox)

    return sorted(propres, key=rang)


def texte_adresse():
    adresses = adresses_wifi()
    if not adresses:
        return ("### Adresse introuvable\nBranche le PC au Wi-Fi de la maison, puis relance 2-LANCER.bat.")
    autres = ""
    if len(adresses) > 1:
        autres = "\n\nSi ça ne marche pas, essaie : " + ", ".join(f"`{a}:{PORT}`" for a in adresses[1:])
    return (
        "## Adresse à écrire dans l'appli SawtDZ\n"
        f"# `{adresses[0]}:{PORT}`\n"
        "N'écris pas 127.0.0.1 : cette adresse ne marche que sur le PC lui-même. "
        "Le téléphone doit être sur le même Wi-Fi que le PC." + autres
    )


def construire_page_complete():
    import gradio as gr

    outil = vd.construire_page()
    with gr.Blocks(title="SawtDZ PC") as racine:
        gr.Markdown("# SawtDZ PC\nLe moteur de voix de l'appli SawtDZ tourne sur ce PC.")
        gr.Markdown(texte_adresse())
        outil.render()
    return racine


def construire_api():
    from fastapi import FastAPI, HTTPException
    from fastapi.responses import JSONResponse, Response
    from pydantic import BaseModel

    app = FastAPI(title="SawtDZ PC", docs_url=None, redoc_url=None, openapi_url=None)

    class Demande(BaseModel):
        texte: str
        voix: str
        modele: str = "darija"
        vitesse: float = 1.0
        qualite: str = "normale"
        graine: int = -1
        sans_voyelles: bool = False
        hauteur: float = 1.0

    @app.get("/sawt/v1/etat")
    def route_etat():
        return JSONResponse(etat())

    @app.post("/sawt/v1/parler")
    def route_parler(d: Demande):  # def (pas async) : tourne a part, la page reste utilisable
        try:
            wave, sr, graine = parler(d.texte, d.voix, d.modele, d.vitesse, d.qualite, d.graine, d.sans_voyelles, d.hauteur)
        except ValueError as e:
            raise HTTPException(status_code=400, detail=str(e))
        except Exception as e:
            import traceback

            vd.JOURNAL.write_text(traceback.format_exc(), encoding="utf-8")
            vd.log("ERREUR (appli) :\n" + traceback.format_exc())
            raise HTTPException(status_code=500, detail=f"{type(e).__name__} : {e}")
        return Response(
            content=wav_bytes(wave, sr),
            media_type="audio/wav",
            headers={"X-Sawt-Graine": str(graine), "X-Sawt-Duree": f"{len(wave) / sr:.2f}"},
        )

    return app


def main():
    if "--telecharger" in sys.argv:
        vd.assurer_vocoder()
        vd.assurer_modele(vd.MODELE_DEFAUT)
        assurer_kokoro()
        vd.log("Modeles prets (darija, francais, anglais). L'arabe d'ecole se telecharge a la 1re utilisation.")
        return
    vd.log("Demarrage de SawtDZ PC...")
    if "--sans-modele" not in sys.argv:
        try:
            vd.vocoder()
            vd.modele(vd.MODELE_DEFAUT)
        except Exception as e:
            vd.log(f"Attention : {e}")
            vd.log("Verifie ta connexion Internet pour le premier lancement, puis relance.")
        try:
            from voix_exemples import ajouter_voix_algeriennes

            ajouter_voix_algeriennes(vd.VOIX, vd.MODELES, vd.FFMPEG, log=vd.log)
        except Exception as e:
            vd.log(f"Voix algeriennes d'exemple pas ajoutees pour l'instant : {e}")
        try:
            kokoro()
        except Exception as e:
            vd.log(f"Voix francais/anglais pas encore pretes : {e}")

    import gradio as gr
    import uvicorn

    app = construire_api()
    page = construire_page_complete().queue()
    app = gr.mount_gradio_app(app, page, path="/", show_error=True)

    adresses = adresses_wifi()
    print("\n" + "#" * 64)
    print("#")
    print("#   SawtDZ PC est pret.")
    print("#")
    if adresses:
        print("#   ADRESSE A ECRIRE DANS L'APPLI SAWTDZ (telephone) :")
        print("#")
        print(f"#        >>>   {adresses[0]}:{PORT}   <<<")
        print("#")
        for a in adresses[1:]:
            print(f"#   (si ca ne marche pas : {a}:{PORT})")
    else:
        print("#   Aucune adresse Wi-Fi trouvee : branche le PC au Wi-Fi puis relance.")
    print("#")
    print("#   N'ecris PAS 127.0.0.1 dans l'appli : cette adresse ne marche")
    print("#   que sur le PC lui-meme.")
    print("#")
    print("#   Garde cette fenetre ouverte. Pour arreter : ferme-la.")
    print("#" * 64 + "\n", flush=True)
    if os.environ.get("VOIX_PAS_DE_NAVIGATEUR") != "1":
        threading.Timer(2.5, lambda: __import__("webbrowser").open(f"http://127.0.0.1:{PORT}")).start()
    uvicorn.run(app, host="0.0.0.0", port=PORT, log_level="warning")


if __name__ == "__main__":
    main()
