# -*- coding: utf-8 -*-
"""Voix Microsoft ar-DZ (Amina) via edge-tts, + une phrase témoin en arabe standard."""
import asyncio, json, subprocess, sys
from pathlib import Path
import edge_tts

sortie = Path(sys.argv[1]); sortie.mkdir(parents=True, exist_ok=True)
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))

async def dire(txt, f, voix="ar-DZ-AminaNeural"):
    await edge_tts.Communicate(txt, voix).save(str(f))

def wav(mp3):
    w = mp3.with_suffix(".wav")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(mp3), "-ar", "24000", "-ac", "1", str(w)], check=True)
    mp3.unlink()

for var in ("v1", "v2"):
    for i, txt in enumerate(P[var], 1):
        f = sortie / f"amina-{var}-s0-l{i}.mp3"
        asyncio.run(dire(txt, f)); wav(f)
f = sortie / "temoin-fusha-amina.mp3"
asyncio.run(dire(P["controle_fusha"], f)); wav(f)
print(sorted(p.name for p in sortie.iterdir()))
