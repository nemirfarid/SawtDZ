# -*- coding: utf-8 -*-
"""
Voix darija BEAUTIZY : outil local de synthese vocale en darija algerienne.

Tout tourne sur ce PC. Les modeles sont telecharges une seule fois depuis
Hugging Face, puis l'outil n'envoie ni texte ni voix a l'exterieur.
Modeles utilises :
  - KasbahTTS V0 (darija algerienne, licence MIT), base F5-TTS / Habibi-TTS
  - Habibi-TTS ALG (algerien, licence Apache 2.0), en option
"""

import os
import re
import socket
import subprocess
import sys
import tempfile
import time
from pathlib import Path

BASE = Path(__file__).resolve().parent.parent
MODELES = BASE / "modeles"
VOIX = BASE / "voix"
TEXTES = BASE / "textes"
RESULTATS = BASE / "resultats"
JOURNAL = BASE / "journal-erreur.txt"
for d in (MODELES, VOIX, TEXTES, RESULTATS):
    d.mkdir(parents=True, exist_ok=True)

# Rien ne part a l'exterieur : pas de statistiques Gradio ni Hugging Face.
os.environ.setdefault("HF_HOME", str(MODELES / "hf"))
os.environ["HF_HUB_DISABLE_TELEMETRY"] = "1"
os.environ["GRADIO_ANALYTICS_ENABLED"] = "False"
os.environ["DO_NOT_TRACK"] = "1"
os.environ["PYTHONIOENCODING"] = "utf-8"

import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
import torch  # noqa: E402

torch.set_num_threads(max(1, os.cpu_count() or 1))

import gradio as gr  # noqa: E402
import imageio_ffmpeg  # noqa: E402
from huggingface_hub import hf_hub_download, snapshot_download  # noqa: E402

FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
try:
    from pydub import AudioSegment

    AudioSegment.converter = FFMPEG
except Exception:
    pass

from f5_tts.infer.utils_infer import load_model, load_vocoder, preprocess_ref_audio_text  # noqa: E402
from f5_tts.model import DiT  # noqa: E402
from habibi_tts.infer.utils_infer import infer_process  # noqa: E402

CONFIG_DIT = dict(dim=1024, depth=22, heads=16, ff_mult=2, text_dim=512, conv_layers=4)

MODELES_VOIX = {
    "KasbahTTS (darija algérienne)": {
        "dossier": MODELES / "kasbah",
        "depots": ["MenaVoice/KasbahTTS-V0", "Voice213DZ/KasbahTTS-V0"],
        "fichiers": {"ckpt": "ALGERIA.safetensors", "vocab": "vocab.txt"},
    },
    "Habibi ALG (algérien, 2e modèle)": {
        "dossier": MODELES / "habibi-alg",
        "depots": ["SWivid/Habibi-TTS"],
        "fichiers": {
            "ckpt": "Specialized/ALG/model_100000.safetensors",
            "vocab": "Specialized/ALG/vocab.txt",
        },
    },
    "EL-HARRACHI (darija algérienne, 399 h)": {
        "dossier": MODELES / "el-harrachi",
        "depots": ["algerian-nlp/EL-HARRACHI"],
        "fichiers": {"ckpt": "el_harrachi_ema_fp16.safetensors", "vocab": "vocab.txt"},
        "special": "harrachi",
    },
    "Habibi MSA (arabe standard, cours NIBRAS)": {
        "dossier": MODELES / "habibi-msa",
        "depots": ["SWivid/Habibi-TTS"],
        "fichiers": {
            "ckpt": "Specialized/MSA/model_200000.safetensors",
            "vocab": "Specialized/MSA/vocab.txt",
        },
    },
}
MODELE_DEFAUT = "KasbahTTS (darija algérienne)"
MODELE_NIBRAS = "Habibi MSA (arabe standard, cours NIBRAS)"


def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] {msg}", flush=True)


# ---------------------------------------------------------------- telechargements


def assurer_vocoder():
    dossier = MODELES / "vocos"
    for f in ("config.yaml", "pytorch_model.bin"):
        if not (dossier / f).exists():
            log(f"Telechargement du vocodeur ({f})...")
            hf_hub_download("charactr/vocos-mel-24khz", f, local_dir=str(dossier))
    return dossier


def assurer_modele(nom):
    info = MODELES_VOIX[nom]
    if info.get("special") == "harrachi":
        import darija_plus

        return darija_plus.assurer_harrachi(MODELES, log)
    dossier = info["dossier"]
    chemins = {k: dossier / v for k, v in info["fichiers"].items()}
    if all(p.exists() for p in chemins.values()):
        return chemins
    derniere_erreur = None
    for depot in info["depots"]:
        try:
            for rel in info["fichiers"].values():
                if not (dossier / rel).exists():
                    log(f"Telechargement de {nom} : {rel} (une seule fois, patiente)...")
                    hf_hub_download(depot, rel, local_dir=str(dossier))
            return chemins
        except Exception as e:  # depot renomme ou absent : on essaie le suivant
            derniere_erreur = e
            log(f"  Echec depuis {depot} : {e}")
    raise RuntimeError(f"Impossible de telecharger {nom} : {derniere_erreur}")


# ---------------------------------------------------------------- chargement

_vocoder = None
_modeles = {}
_asr = None


def vocoder():
    global _vocoder
    if _vocoder is None:
        d = assurer_vocoder()
        _vocoder = load_vocoder(vocoder_name="vocos", is_local=True, local_path=str(d).replace("\\", "/"))
    return _vocoder


def modele(nom):
    if nom not in _modeles:
        ch = assurer_modele(nom)
        log(f"Chargement de {nom}...")
        cfg = CONFIG_DIT
        if MODELES_VOIX[nom].get("special") == "harrachi":
            import darija_plus

            cfg = darija_plus.CONFIG_HARRACHI
        _modeles[nom] = load_model(DiT, cfg, str(ch["ckpt"]), vocab_file=str(ch["vocab"]))
    return _modeles[nom]


def preparer_texte(nom_modele, texte):
    """EL-HARRACHI attend un texte nettoye (alif sans hamza, sans guillemets...)."""
    if MODELES_VOIX.get(nom_modele, {}).get("special") == "harrachi":
        import darija_plus

        return darija_plus.normaliser_darija(texte)
    return texte


def transcrire(wav_path):
    """Ecrit ce que dit la voix de reference (une seule fois par voix)."""
    global _asr
    if _asr is None:
        from transformers import pipeline

        d = MODELES / "whisper-turbo"
        if not (d / "config.json").exists():
            log("Telechargement de l'outil qui ecrit le texte de la voix (une seule fois, ~1,6 Go)...")
            snapshot_download(
                "openai/whisper-large-v3-turbo",
                local_dir=str(d),
                allow_patterns=["*.json", "*.txt", "model.safetensors"],
            )
        dev = "cuda" if torch.cuda.is_available() else "cpu"
        _asr = pipeline(
            "automatic-speech-recognition",
            model=str(d),
            dtype=torch.float16 if dev == "cuda" else torch.float32,
            device=dev,
        )
    # On donne le son deja decode : le pipeline n'a pas besoin de ffmpeg dans le PATH (Windows).
    wav16 = Path(tempfile.mkdtemp(prefix="voixdz_asr_")) / "ref16k.wav"
    subprocess.run(
        [FFMPEG, "-hide_banner", "-loglevel", "error", "-y", "-i", str(wav_path), "-ac", "1", "-ar", "16000", str(wav16)],
        check=True,
    )
    son, sr = sf.read(str(wav16), dtype="float32")
    r = _asr(
        {"raw": son, "sampling_rate": sr},
        generate_kwargs={"task": "transcribe", "language": "arabic"},
        return_timestamps=False,
    )
    return r["text"].strip()


# ---------------------------------------------------------------- audio


def vers_wav(source, dest, max_s=12):
    subprocess.run(
        [FFMPEG, "-hide_banner", "-loglevel", "error", "-y", "-i", str(source),
         "-t", str(max_s), "-ac", "1", "-ar", "24000", str(dest)],
        check=True,
    )


def vers_mp3(wav, mp3):
    subprocess.run(
        [FFMPEG, "-hide_banner", "-loglevel", "error", "-y", "-i", str(wav),
         "-codec:a", "libmp3lame", "-b:a", "192k", str(mp3)],
        check=True,
    )


def voix_disponibles():
    return sorted(p.name for p in VOIX.iterdir() if p.suffix.lower() in (".wav", ".mp3", ".m4a", ".ogg"))


def texte_ref_fichier(nom_voix):
    return VOIX / (Path(nom_voix).stem + ".txt")


def lire_texte_ref(nom_voix):
    if not nom_voix:
        return ""
    t = texte_ref_fichier(nom_voix)
    return t.read_text(encoding="utf-8").strip() if t.exists() else ""


def avertissements(texte, nom_modele=None):
    msgs = []
    if re.search(r"[A-Za-zÀ-ÿ]", texte):
        msgs.append("Le texte contient des lettres latines : écris-les en arabe (ex. بيوتيزي, أندرويد).")
    if re.search(r"[0-9٠-٩]", texte):
        msgs.append("Le texte contient des chiffres : écris-les en lettres (ex. خمسة).")
    if nom_modele != MODELE_NIBRAS and re.search(r"[\u064B-\u0652]", texte):
        msgs.append("Le texte contient des voyelles (tachkil) : le modèle préfère sans.")
    return msgs


# ---------------------------------------------------------------- generation


def generer(*args, progress=gr.Progress()):
    try:
        return _generer(*args, progress=progress)
    except gr.Error:
        raise
    except Exception as e:
        import traceback

        detail = traceback.format_exc()
        JOURNAL.write_text(detail, encoding="utf-8")
        log("ERREUR :\n" + detail)
        raise gr.Error(f"Erreur : {type(e).__name__} : {e}. Le détail est dans le fichier journal-erreur.txt du dossier VOIX_DARIJA.")


def _generer(nom_modele, nom_voix, voix_perso, texte_ref, texte, vitesse, qualite, graine, progress=None):
    texte = (texte or "").strip()
    if not texte:
        raise gr.Error("Écris ou colle d'abord le texte à lire.")
    for m in avertissements(texte, nom_modele):
        gr.Warning(m)

    # 1. voix de reference
    source = voix_perso or (VOIX / nom_voix if nom_voix else None)
    if not source or not Path(source).exists():
        raise gr.Error("Choisis une voix dans la liste, ou enregistre / dépose ta propre voix.")
    tmpdir = Path(tempfile.mkdtemp(prefix="voixdz_"))
    ref_wav = tmpdir / "reference.wav"
    progress(0.05, desc="Préparation de la voix de référence")
    vers_wav(source, ref_wav)

    texte_ref = (texte_ref or "").strip()
    if not texte_ref:
        progress(0.1, desc="J'écris ce que dit la voix de référence (une seule fois)")
        texte_ref = transcrire(str(ref_wav))
        if nom_voix and not voix_perso:
            texte_ref_fichier(nom_voix).write_text(texte_ref, encoding="utf-8")
        gr.Info("Texte de la voix écrit automatiquement. Corrige-le si besoin, il sera gardé.")
    elif nom_voix and not voix_perso:
        texte_ref_fichier(nom_voix).write_text(texte_ref, encoding="utf-8")

    if voix_perso:
        # On garde la nouvelle voix dans le dossier voix pour la retrouver dans la liste au prochain lancement.
        import hashlib
        import shutil

        empreinte = hashlib.md5(ref_wav.read_bytes()).hexdigest()[:8]
        garde = VOIX / f"ma-voix-{empreinte}.wav"
        if not garde.exists():
            shutil.copy(ref_wav, garde)
        texte_ref_fichier(garde.name).write_text(texte_ref, encoding="utf-8")
        log(f"Voix gardee : {garde.name}")

    ref_audio, texte_ref_ok = preprocess_ref_audio_text(str(ref_wav), texte_ref, show_info=log)

    # 2. modele
    progress(0.2, desc="Chargement du modèle (plus long la 1re fois)")
    mdl = modele(nom_modele)
    voc = vocoder()

    # 3. synthese
    graine = int(graine) if graine is not None and int(graine) >= 0 else int(np.random.randint(0, 2**31 - 1))
    torch.manual_seed(graine)
    nfe = 16 if qualite.startswith("Rapide") else 32
    debut = time.time()
    log(f"Generation ({nom_modele}, nfe={nfe}, vitesse={vitesse}, graine={graine})...")
    progress(0.3, desc="Je fabrique la voix (quelques minutes sans carte graphique)")
    wave, sr, _ = infer_process(
        ref_audio, texte_ref_ok, preparer_texte(nom_modele, texte), mdl, voc,
        nfe_step=nfe, speed=float(vitesse), show_info=log,
    )
    log(f"Termine en {time.time() - debut:.0f} s")

    # 4. fichiers
    horo = time.strftime("%Y%m%d-%H%M%S")
    wav = RESULTATS / f"voix-darija-{horo}.wav"
    mp3 = RESULTATS / f"voix-darija-{horo}.mp3"
    sf.write(str(wav), np.asarray(wave, dtype=np.float32), sr)
    try:
        vers_mp3(wav, mp3)
        sortie = mp3
    except Exception as e:
        log(f"MP3 impossible ({e}), je garde le WAV.")
        sortie = wav
    duree = len(wave) / sr
    info = f"Fait en {time.time() - debut:.0f} s. Durée : {duree:.1f} s. Graine : {graine} (réutilise-la pour refaire la même prise). Fichier gardé dans le dossier resultats."
    return str(sortie), str(sortie), texte_ref, info


def ip_locale():
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("10.255.255.255", 1))  # aucune donnee n'est envoyee
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return None


def construire_page():
    textes_exemples = sorted(TEXTES.glob("*.txt"))
    texte_defaut = textes_exemples[0].read_text(encoding="utf-8").strip() if textes_exemples else ""
    voix = voix_disponibles()
    preferees = ["algerienne-1.wav", "wiam-femme.wav"]
    voix_defaut = next((v for v in preferees if v in voix), voix[0] if voix else None)

    with gr.Blocks(title="Voix darija BEAUTIZY") as page:
        gr.Markdown("## Voix darija BEAUTIZY\nColle ton texte en arabe, choisis la voix, puis appuie sur **Créer la voix**.")
        with gr.Row():
            with gr.Column():
                texte = gr.Textbox(label="Texte à lire (arabe seulement, chiffres en lettres)", value=texte_defaut, lines=6, rtl=True)
                choix_voix = gr.Dropdown(voix, value=voix_defaut, label="Voix de référence (dossier voix)")
                voix_perso = gr.Audio(label="Ou ta propre voix : enregistre 5 à 12 s, ou dépose un fichier", sources=["microphone", "upload"], type="filepath")
                texte_ref = gr.Textbox(label="Ce que dit la voix de référence (laisse vide : je l'écris moi-même)", value=lire_texte_ref(voix_defaut), lines=2, rtl=True)
                with gr.Accordion("Réglages", open=False):
                    nom_modele = gr.Radio(list(MODELES_VOIX), value=MODELE_DEFAUT, label="Modèle")
                    qualite = gr.Radio(["Normale (meilleure)", "Rapide (2 fois plus vite)"], value="Normale (meilleure)", label="Qualité")
                    vitesse = gr.Slider(0.7, 1.3, value=1.0, step=0.05, label="Vitesse de parole")
                    graine = gr.Number(value=-1, precision=0, label="Graine (-1 = une prise différente à chaque fois)")
                bouton = gr.Button("Créer la voix", variant="primary")
            with gr.Column():
                audio = gr.Audio(label="Résultat", type="filepath")
                fichier = gr.File(label="Télécharger le MP3")
                info = gr.Markdown()
                gr.Markdown(
                    "Astuces : si un mot est répété ou mal dit, appuie encore sur **Créer la voix** "
                    "(chaque prise est différente) ou coupe le texte en deux. Les fichiers sont aussi dans le dossier **resultats**."
                )

        choix_voix.change(lire_texte_ref, choix_voix, texte_ref)
        voix_perso.change(lambda a: "" if a else gr.update(), voix_perso, texte_ref)
        bouton.click(
            generer,
            [nom_modele, choix_voix, voix_perso, texte_ref, texte, vitesse, qualite, graine],
            [audio, fichier, texte_ref, info],
            concurrency_limit=1,
        )
    return page


if __name__ == "__main__":
    if "--telecharger" in sys.argv:
        assurer_vocoder()
        assurer_modele(MODELE_DEFAUT)
        log("Modeles prets.")
        sys.exit(0)
    log("Demarrage de Voix darija BEAUTIZY...")
    try:
        vocoder()
        modele(MODELE_DEFAUT)
    except Exception as e:
        log(f"Attention : {e}")
        log("Verifie ta connexion Internet pour le premier lancement, puis relance.")
    try:
        from voix_exemples import ajouter_voix_algeriennes

        ajouter_voix_algeriennes(VOIX, MODELES, FFMPEG, log=log)
    except Exception as e:
        log(f"Voix algeriennes d'exemple pas ajoutees pour l'instant : {e}")
    ip = ip_locale()
    print("\n" + "=" * 60)
    print(f" La page s'ouvre dans ton navigateur : http://127.0.0.1:{os.environ.get('VOIX_PORT', '7860')}")
    if ip:
        print(f" Sur ton telephone (meme Wi-Fi) : http://{ip}:7860")
    print(" Pour arreter : ferme cette fenetre.")
    print("=" * 60 + "\n", flush=True)
    port = int(os.environ.get("VOIX_PORT", "7860"))
    page = construire_page().queue()
    page.launch(
        server_name="0.0.0.0",
        server_port=port,
        inbrowser=False,
        share=False,
        prevent_thread_lock=True,
        show_error=True,
        theme=gr.themes.Soft(font=["Arial", "sans-serif"], font_mono=["Consolas", "monospace"]),
    )
    if os.environ.get("VOIX_PAS_DE_NAVIGATEUR") != "1":
        import webbrowser

        webbrowser.open(f"http://127.0.0.1:{port}")
    page.block_thread()
