# tools/ (nicht Teil des Mods)

- `dev/DevHarness.java.txt` – Test-Harness für den Dev-Client (Anleitung in `docs/WORKFLOW.md`). Absichtlich `.txt`, damit es
  nicht mitgebaut wird.
- `neu_forge_crawl.py` – lädt Item-Dateien aus dem NotEnoughUpdates-REPO (MIT) und schreibt eine kompakte Rezepttabelle.
  `python -I tools/neu_forge_crawl.py <download-ordner> tools/data/forge_recipes.json`. Neue Ziel-Items in `SEEDS` ergänzen.
- `neu_accessories.py` – baut aus dem NotEnoughUpdates-REPO (MIT) die Accessoire-Tabelle (`accessories.tsv`: Seltenheit, Familie,
  Stufe, nie vorschlagen) und die Pet-Level (`pet_levels.json`). `python -I tools/neu_accessories.py <master.zip> <parents.json>
  <pets.json> <ausgabe-ordner>`, danach beide Dateien nach `src/main/resources/assets/skyglass/data/` (Lizenz liegt daneben).
- `data/forge_recipes.json` – Ergebnis (203 Items). Format in `docs/FORGE-PLANNER-SPEC.md`. Lizenz: `data/neu.LICENSE.txt`.
