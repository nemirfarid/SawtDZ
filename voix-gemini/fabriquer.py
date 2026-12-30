# -*- coding: utf-8 -*-
"""Fabrique des voix avec la synthese vocale Gemini (Google), a partir d'un fichier de lot.

La cle est lue dans la variable d'environnement GEMINI_API_KEY (secret GitHub) et n'est jamais affichee.
Usage : python fabriquer.py <mode> <lot.json> <dossier_sortie>
  mode = verifier  : liste les modeles de voix que la cle peut utiliser (ne consomme pas de voix)
  mode = fabriquer : cree les voix concues puis fabrique chaque prise du lot

Quota gratuit : environ 3 voix par minute et 10 par jour et par modele. Le script attend entre deux
appels, s'arrete proprement sur la limite du jour et note les prises reportees dans rapport.json.
"""
import base64, io, json, os, re, sys, time, urllib.error, urllib.request, wave
from pathlib import Path

API = "https://generativelanguage.googleapis.com/v1beta"
CLE = os.environ.get("GEMINI_API_KEY", "").strip()


def appel(methode, chemin, corps=None, delai=180):
    data = json.dumps(corps).encode("utf-8") if corps is not None else None
    req = urllib.request.Request(API + chemin, data=data, method=methode)
    req.add_header("x-goog-api-key", CLE)
    req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=delai) as r:
            return r.status, json.loads(r.read().decode("utf-8") or "{}")
    except urllib.error.HTTPError as e:
        texte = e.read().decode("utf-8", "replace")
        try:
            return e.code, json.loads(texte)
        except ValueError:
            return e.code, {"brut": texte[:2000]}
    except Exception as e:  # reseau
        return 0, {"erreur_reseau": repr(e)}


def ecrire_wav(chemin, pcm, taux=24000):
    with wave.open(str(chemin), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(taux); w.writeframes(pcm)


def enregistrer_audio(chemin, donnees_b64, mime=""):
    brut = base64.b64decode(donnees_b64)
    if brut[:4] == b"RIFF":
        Path(chemin).write_bytes(brut)
    else:
        m = re.search(r"rate=(\d+)", mime or "")
        ecrire_wav(chemin, brut, int(m.group(1)) if m else 24000)
    with wave.open(str(chemin)) as w:
        return round(w.getnframes() / w.getframerate(), 2)


def trouver_audio(obj):
    """Dernier bloc audio (base64) dans une reponse, quelle que soit sa forme."""
    trouves = []
    def fouille(o):
        if isinstance(o, dict):
            if isinstance(o.get("inlineData"), dict) and o["inlineData"].get("data"):
                trouves.append((o["inlineData"]["data"], o["inlineData"].get("mimeType", "")))
            elif o.get("type") == "audio" and isinstance(o.get("data"), str):
                trouves.append((o["data"], o.get("mime_type", o.get("mimeType", ""))))
            for v in o.values():
                fouille(v)
        elif isinstance(o, list):
            for v in o:
                fouille(v)
    fouille(obj)
    return trouves[-1] if trouves else (None, "")


def resume_erreur(code, rep):
    err = rep.get("error", rep) if isinstance(rep, dict) else rep
    txt = json.dumps(err, ensure_ascii=False)
    return f"HTTP {code} : {txt[:900]}"


def quota_du_jour(code, rep):
    if code != 429:
        return False
    t = json.dumps(rep).lower()
    return "perday" in t or "per day" in t or "per_day" in t or "requests_per_day" in t


def verifier(sortie):
    code, rep = appel("GET", "/models?pageSize=500")
    rapport = {"mode": "verifier", "http": code}
    if code == 200:
        noms = [m.get("name", "") for m in rep.get("models", [])]
        rapport["cle"] = "valide"
        rapport["modeles_voix"] = [n for n in noms if "tts" in n.lower()]
    else:
        rapport["cle"] = "refusee"
        rapport["erreur"] = resume_erreur(code, rep)
    (sortie / "rapport.json").write_text(json.dumps(rapport, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(rapport, ensure_ascii=False, indent=2))
    return code == 200


def concevoir_voix(v, sortie):
    """Voix concue a partir d'une description (gemini 3.8). Renvoie l'identifiant voice_..."""
    for langue in v.get("langues", ["ar-DZ", "ar"]):
        corps = {"store": True, "voice": {
            "model": v.get("modele", "gemini-3.8-flash-tts"), "type": "prompted",
            "display_name": v["id_local"], "gender": v.get("genre", "female"),
            "language_code": langue, "prompted": {"input": v["description"]}}}
        code, rep = appel("POST", "/voices", corps)
        if code == 200:
            ident = None
            def cherche(o):
                nonlocal ident
                if isinstance(o, dict):
                    for k, val in o.items():
                        if isinstance(val, str) and k in ("id", "name", "voice") and "voice" in val and ident is None:
                            ident = val.split("/")[-1]
                        cherche(val)
                elif isinstance(o, list):
                    for x in o: cherche(x)
            cherche(rep)
            b64, mime = trouver_audio(rep.get("sample_audio", rep))
            if not b64 and isinstance(rep.get("sample_audio"), dict):
                b64, mime = rep["sample_audio"].get("data"), rep["sample_audio"].get("mime_type", "")
            duree = enregistrer_audio(sortie / f"voix-concue-{v['id_local']}-apercu.wav", b64, mime) if b64 else None
            return {"ok": bool(ident), "voix": ident, "langue": langue, "apercu_s": duree,
                    "erreur": None if ident else "identifiant introuvable : " + json.dumps(rep)[:600]}
        res = {"ok": False, "langue": langue, "erreur": resume_erreur(code, rep)}
        if code not in (400,):
            return res
        time.sleep(5)
    return res


def fabriquer_prise(p, textes, styles, voix_concues):
    modele = p.get("modele", "gemini-3.8-flash-tts")
    texte = textes.get(p["texte"], p["texte"])
    style = styles.get(p.get("style", ""), p.get("style", ""))
    voix = p.get("voix", "Kore")
    if voix.startswith("@"):
        voix = voix_concues.get(voix[1:])
        if not voix:
            return 0, {"error": "voix concue absente"}
    gen = {}
    if "temperature" in p:
        gen["temperature"] = p["temperature"]
    if p.get("api", "interactions") == "interactions":
        contenu = {"type": "text", "text": texte}
        if style:
            contenu["annotations"] = [{"type": "speech_metadata", "style": style}]
        corps = {"model": modele, "input": [{"type": "user_input", "content": [contenu]}],
                 "response_format": {"type": "audio"},
                 "generation_config": dict(gen, speech_config=[{"voice": voix}])}
        return appel("POST", "/interactions", corps)
    # anciens modeles : la consigne de style se place avant le texte
    invite = f"{style}\n\n{texte}" if style else texte
    corps = {"contents": [{"role": "user", "parts": [{"text": invite}]}],
             "generationConfig": dict(gen, responseModalities=["AUDIO"],
                                      speechConfig={"voiceConfig": {"prebuiltVoiceConfig": {"voiceName": voix}}})}
    return appel("POST", f"/models/{modele}:generateContent", corps)


def main():
    mode, lot_f, sortie = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3])
    sortie.mkdir(parents=True, exist_ok=True)
    if not CLE:
        msg = "Secret GEMINI_API_KEY absent : ajoute-le dans Settings > Secrets and variables > Actions."
        (sortie / "rapport.json").write_text(json.dumps({"mode": mode, "cle": "absente", "erreur": msg}, ensure_ascii=False, indent=2), encoding="utf-8")
        print("::error::" + msg)
        return 1
    if mode == "verifier":
        return 0 if verifier(sortie) else 1

    lot = json.loads(lot_f.read_text(encoding="utf-8"))
    textes, styles = lot.get("textes", {}), lot.get("styles", {})
    pause = float(lot.get("pause_s", 22))
    rapport = {"mode": mode, "lot": lot.get("nom", lot_f.stem), "voix_concues": {}, "prises": []}
    voix_concues = dict(lot.get("voix_connues", {}))
    epuises = set()

    for v in lot.get("voix_concues", []):
        if v["id_local"] in voix_concues:
            continue
        r = concevoir_voix(v, sortie)
        rapport["voix_concues"][v["id_local"]] = r
        print(f"voix concue {v['id_local']} : {r}")
        if r.get("ok"):
            voix_concues[v["id_local"]] = r["voix"]
        time.sleep(pause)

    premier = True
    for p in lot["prises"]:
        modele = p.get("modele", "gemini-3.8-flash-tts")
        ligne = {"id": p["id"], "modele": modele, "voix": p.get("voix", "Kore"), "texte": p["texte"], "style": p.get("style", "")}
        if modele in epuises:
            ligne.update(ok=False, erreur="reportee : limite du jour atteinte pour ce modele")
            rapport["prises"].append(ligne); continue
        if not premier:
            time.sleep(pause)
        premier = False
        for essai in range(2):
            code, rep = fabriquer_prise(p, textes, styles, voix_concues)
            if code == 429 and not quota_du_jour(code, rep) and essai == 0:
                print("limite par minute : attente 65 s"); time.sleep(65); continue
            break
        b64, mime = trouver_audio(rep) if code == 200 else (None, "")
        if b64:
            duree = enregistrer_audio(sortie / f"{p['id']}.wav", b64, mime)
            ligne.update(ok=True, duree_s=duree)
        else:
            ligne.update(ok=False, erreur=resume_erreur(code, rep) if code != 200 else "reponse sans audio : " + json.dumps(rep)[:600])
            if quota_du_jour(code, rep):
                epuises.add(modele)
                ligne["erreur"] = "limite du jour atteinte : " + ligne["erreur"]
        print(f"{p['id']} : {'OK ' + str(ligne.get('duree_s')) + ' s' if ligne['ok'] else ligne['erreur'][:300]}")
        rapport["prises"].append(ligne)

    rapport["reussies"] = sum(1 for x in rapport["prises"] if x["ok"])
    (sortie / "rapport.json").write_text(json.dumps(rapport, ensure_ascii=False, indent=2), encoding="utf-8")
    return 0 if rapport["reussies"] else 1


if __name__ == "__main__":
    sys.exit(main())
