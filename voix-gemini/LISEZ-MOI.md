# Voix darija Gemini (BEAUTIZY)

Fabrique les voix off darija avec la synthèse vocale de Google (Gemini), sans enregistrement de NEMIR.

- Clé : secret GitHub `GEMINI_API_KEY` (Settings > Secrets and variables > Actions). Jamais dans le code.
- Lancer : changer `voix-gemini/commande.json` (`{"mode": "fabriquer", "lot": "lots/xx.json"}`) sur la branche `voix-gemini`,
  ou Actions > « Voix Gemini (darija) » > Run workflow. `verifier` teste seulement la clé.
- Résultats : branche `voix-gemini-resultats`, dossier `resultats/<date>-<lot>-<run>/` (WAV 24 kHz, rapport.json, mesures.json).
- Quota gratuit : environ 10 voix par jour par modèle (3 par minute). Une prise = un texte entier.
- Le darija des textes est écrit par Claude : à faire relire par une personne d'ici avant publication.
