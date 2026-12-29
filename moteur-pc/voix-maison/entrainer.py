# -*- coding: utf-8 -*-
"""Étape 2b : apprend l'accent algérien à Chatterbox (MIT) par LoRA sur son transformeur T3, sur processeur
(GitHub Actions gratuit). Entraînement par tranches de temps : reprend l'adaptateur précédent s'il existe.
Puis fabrique les 3 phrases BEAUTIZY avec la voix « maison » (empreinte moyenne de plusieurs locutrices).
Usage : python entrainer.py <donnees.pt> <vivier> <reprise|-> <sortie> <minutes>"""
import json, random, re, sys, time
from pathlib import Path
import librosa, numpy as np, soundfile as sf, torch, torch.nn.functional as F
from chatterbox.mtl_tts import ChatterboxMultilingualTTS
from chatterbox.models.t3.modules.cond_enc import T3Cond
from chatterbox.models.s3tokenizer import S3_SR
from chatterbox.models.s3gen import S3GEN_SR

D, V, R, S, MIN = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], Path(sys.argv[4]), float(sys.argv[5])
S.mkdir(parents=True, exist_ok=True)
torch.set_num_threads(4); torch.manual_seed(0); random.seed(int(time.time()))
m = ChatterboxMultilingualTTS.from_pretrained(device="cpu")
t3, hp = m.t3, m.t3.hp
data = torch.load(D, weights_only=False)
ex, par_loc, val = data["ex"], data["par_loc"], set(data["val"])
train = [i for i in range(len(ex)) if i not in val]

class LoRA(torch.nn.Module):
    """Petite couche apprise ajoutée à côté d'une couche figée du modèle (W + B·A·échelle)."""
    def __init__(self, base, r=16, alpha=32):
        super().__init__()
        self.base, self.echelle = base, alpha / r
        self.lora_A = torch.nn.Parameter(torch.randn(r, base.in_features) * 0.01)
        self.lora_B = torch.nn.Parameter(torch.zeros(base.out_features, r))
    def forward(self, x):
        return self.base(x) + (x @ self.lora_A.t() @ self.lora_B.t()) * self.echelle

CIBLES = ("q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj")
for nom_mod, mod in list(t3.tfmr.named_modules()):
    for enfant in CIBLES:
        if isinstance(getattr(mod, enfant, None), torch.nn.Linear):
            setattr(mod, enfant, LoRA(getattr(mod, enfant)))
def etat_lora():
    return {k: v.detach().clone() for k, v in t3.tfmr.state_dict().items() if "lora_" in k}
etat = {"pas": 0, "vus": 0, "pertes": []}
if R != "-" and Path(R, "adaptateur.pt").exists():
    t3.tfmr.load_state_dict(torch.load(Path(R, "adaptateur.pt")), strict=False)
    etat = json.loads(Path(R, "etat.json").read_text())
    print("reprise :", etat["pas"], "pas déjà faits", flush=True)
for n, p in t3.named_parameters():
    p.requires_grad = "lora_" in n
params = [p for p in t3.parameters() if p.requires_grad]
print(f"paramètres entraînés : {sum(p.numel() for p in params)/1e6:.1f} M", flush=True)
opt = torch.optim.AdamW(params, lr=1e-4, weight_decay=0.0)
if R != "-" and Path(R, "optim.pt").exists():
    opt.load_state_dict(torch.load(Path(R, "optim.pt")))

def cond(i):
    e = ex[i]; autres = [j for j in par_loc[e["loc"]] if j != i] or [i]
    pr = ex[random.choice(autres)]["parole"][1:-1][: hp.speech_cond_prompt_len]
    return T3Cond(speaker_emb=e["emb"][None], cond_prompt_speech_tokens=pr[None],
                  emotion_adv=0.5 * torch.ones(1, 1, 1))

def perte(i):
    e = ex[i]; tt, sp = e["texte"][None], e["parole"][None]
    out = t3.forward(t3_cond=cond(i), text_tokens=tt, text_token_lens=torch.tensor([tt.size(1)]),
                     speech_tokens=sp, speech_token_lens=torch.tensor([sp.size(1)]), training=True)
    return F.cross_entropy(out.speech_logits[0, :-1], sp[0, 1:])

if etat["pas"] == 0:
    t3.eval()
    with torch.inference_mode():
        v0 = float(np.mean([perte(i).item() for i in sorted(val)]))
    etat["validation"] = [{"pas": 0, "perte": round(v0, 4)}]
    print("perte de validation avant entraînement :", v0, flush=True)
    t3.train()
ACC, fin = 8, time.time() + MIN * 60
t3.train(); opt.zero_grad(); cumul = 0.0
while time.time() < fin:
    i = random.choice(train)
    l = perte(i) / ACC; l.backward(); cumul += l.item(); etat["vus"] += 1
    if etat["vus"] % ACC == 0:
        torch.nn.utils.clip_grad_norm_(params, 1.0); opt.step(); opt.zero_grad(); etat["pas"] += 1
        etat["pertes"].append(round(cumul, 4)); cumul = 0.0
        if etat["pas"] % 10 == 0:
            print(f"pas {etat['pas']} ({etat['vus']} extraits) perte {np.mean(etat['pertes'][-10:]):.3f}", flush=True)
t3.eval()
torch.save(etat_lora(), S / "adaptateur.pt"); torch.save(opt.state_dict(), S / "optim.pt")
(S / "etat.json").write_text(json.dumps(etat))
try:
    with torch.inference_mode():
        vp = float(np.mean([perte(i).item() for i in sorted(val)]))
    etat.setdefault("validation", []).append({"pas": etat["pas"], "perte": round(vp, 4)})
    print("perte de validation :", vp, flush=True)
    (S / "etat.json").write_text(json.dumps(etat))
except Exception as e:  # noqa
    print("validation impossible :", repr(e), flush=True)

# --- écoute : voix maison (empreinte moyenne du vivier) avec l'accent appris
P = json.loads((Path(__file__).parent / "phrases.json").read_text(encoding="utf-8"))
viv = json.loads((V / "vivier.json").read_text(encoding="utf-8"))
ve_l, xv_l = [], []
for c in viv:
    w24, _ = librosa.load(str(V / c["fichier"]), sr=S3GEN_SR)
    w16 = librosa.resample(w24, orig_sr=S3GEN_SR, target_sr=S3_SR)
    ve_l.append(torch.from_numpy(m.ve.embeds_from_wavs([w16], sample_rate=S3_SR)).mean(0))
    with torch.inference_mode():
        xv_l.append(m.s3gen.speaker_encoder.inference(torch.from_numpy(w16).float().unsqueeze(0)).squeeze(0))
ve_moy = torch.stack(ve_l).mean(0, keepdim=True); ve_moy = ve_moy / ve_moy.norm(dim=-1, keepdim=True)
xv_moy = torch.stack(xv_l).mean(0, keepdim=True)
amorce = next(c for c in viv if c["fichier"].endswith("-1.wav"))
TK = re.compile(r"[\u064B-\u0652\u0670]")
nom = f"entraine-p{etat['pas']}"
m.prepare_conditionals(str(V / amorce["fichier"]), exaggeration=0.5)
m.conds.t3.speaker_emb = ve_moy; m.conds.gen["embedding"] = xv_moy
morceaux = []
for i, txt in enumerate(P["v1"], 1):
    torch.manual_seed(100 + i)
    w = m.generate(TK.sub("", txt), language_id="ar").squeeze().cpu().numpy().astype(np.float32)
    sf.write(S / f"chatterbox-{nom}-l{i}.wav", w, m.sr)
    morceaux += [w, np.zeros(int(0.35 * m.sr), np.float32)]
sf.write(S / f"chatterbox-{nom}.wav", np.concatenate(morceaux[:-1]), m.sr)
print("extraits fabriqués :", nom, flush=True)
