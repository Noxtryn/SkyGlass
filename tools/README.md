# tools/ (nicht Teil des Mods)

- `dev/DevHarness.java.txt` – Test-Harness für den Dev-Client (Anleitung in `docs/WORKFLOW.md`). Absichtlich `.txt`, damit es
  nicht mitgebaut wird.
- `neu_forge_crawl.py` – lädt Item-Dateien aus dem NotEnoughUpdates-REPO (MIT) und schreibt eine kompakte Rezepttabelle.
  `python -I tools/neu_forge_crawl.py <download-ordner> tools/data/forge_recipes.json`. Neue Ziel-Items in `SEEDS` ergänzen.
- `neu_accessories.py` – baut aus dem NotEnoughUpdates-REPO (MIT) die Accessoire-Tabelle (`accessories.tsv`: Seltenheit, Familie,
  Stufe, nie vorschlagen) und die Pet-Level (`pet_levels.json`). `python -I tools/neu_accessories.py <master.zip> <parents.json>
  <pets.json> <ausgabe-ordner>`, danach beide Dateien nach `src/main/resources/assets/skyglass/data/` (Lizenz liegt daneben).
- `shrepo_spots.py` – baut aus dem SkyHanni-REPO (MIT) `foraging_spots.json` (Schutzbäume, Hideonleaf/Hideonsun, Honeyhives),
  `fame_ranks.json` und `composter.json`. `python -I tools/shrepo_spots.py <GALATEA.json> <TORRHUS_CANYON.json> <FameRank.json>
  <Garden.json> src/main/resources/assets/skyglass/data` (die Lizenz als `<name>.LICENSE.txt` daneben legen).
- `shrepo_graphs.py` (23.12.2026, statt `shrepo_mines.py` und `shrepo_islands.mjs`) – baut alle Inselwege und die Fairy Souls dazu: `python3 -I tools/shrepo_graphs.py
  <Ordner mit constants/island_graphs/*.json aus dem SkyHanni-REPO> <constants/fairy_souls.json aus dem NEU-REPO> src/main/resources/assets/skyglass/data` →
  `mining_graphs`, `farming_graph`, `spider_graph`, `tunnels_graph`, `island_graphs` (`.json.gz`) und `fairy_souls.json` (beides MIT, Lizenzen liegen daneben). Beide Quellen immer
  **zusammen** neu holen: Hypixel baut Inseln um (Hub, Gold Mine, Deep Caverns im Dezember 2026), und Seelen aus einer alten Liste hängen dann in der Luft. Das Werkzeug bricht ab, wenn
  zu einer Seele kein Weg führt. Stand: SkyHanni-REPO `cf1cf3a` (22.12.2026), NEU-REPO `aaace7f` (12.12.2026).
- `neu_hotm.py` – rechnet die HotM-/HotF-Kostenformeln des NEU-REPO (MIT) in Tabellen um (`hotm_costs.json`).
  `python -I tools/neu_hotm.py <master.zip> src/main/resources/assets/skyglass/data` (Lizenz als `hotm_costs.LICENSE.txt` daneben).
- `art/` – Bilder, README-Grafik und Film (`docs/WORKFLOW.md`); `ghost_pack.py` – die Blockbilder des Ghost-Pakets, selbst gerechnet.
- `data/forge_recipes.json` – Ergebnis (203 Items). Format in `docs/FORGE-PLANNER-SPEC.md`. Lizenz: `data/neu.LICENSE.txt`.
- `icons/symbols.py` – die Symbole der Kategorien, des Auktionshauses und Bazaars und der Diana-Seiten (weiß ohne Kachel, 96 px, 8 Spalten; Farbe in `settings/App`). Neu malen: `python3 tools/icons/symbols.py [vorschau.png]`.
- `icons/duo.py` – Farming-, Commission- und HUD-Symbole in der Hand von `icons/symbols.py` (Linien und eine ruhige zweite Lage). Bauen: `python3 tools/icons/duo.py [vorschau.png]`; Reihenfolge = `garden/FarmIcons`, `mining/CommissionIcons`, `ui/Signs`.

- `tools/icons/pack.py`: die 121 Menü-Icons des Packs „SkyGlass Icons Modern“ (512 px), in derselben Handschrift wie `symbols.py` und `duo.py`. Danach auch in den Texturpack-Ordner `skyglass_menu_icons` kopieren.
