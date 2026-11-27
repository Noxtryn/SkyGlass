# tools/ (nicht Teil des Mods)

- `dev/DevHarness.java.txt` – Test-Harness für den Dev-Client (Anleitung in `docs/WORKFLOW.md`). Absichtlich `.txt`, damit es
  nicht mitgebaut wird.
- `neu_forge_crawl.py` – lädt Item-Dateien aus dem NotEnoughUpdates-REPO (MIT) und schreibt eine kompakte Rezepttabelle.
  `python -I tools/neu_forge_crawl.py <download-ordner> tools/data/forge_recipes.json`. Neue Ziel-Items in `SEEDS` ergänzen.
- `data/forge_recipes.json` – Ergebnis (203 Items). Format in `docs/FORGE-PLANNER-SPEC.md`. Lizenz: `data/neu.LICENSE.txt`.
