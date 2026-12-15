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
- `shrepo_mines.py` – baut aus den SkyHanni-REPO-Inselkarten (MIT) `mining_graphs.json.gz` (Wegnetz und benannte Orte der Deep Caverns,
  Dwarven Mines, Crystal Hollows). `python -I tools/shrepo_mines.py <DEEP_CAVERNS.json> <DWARVEN_MINES.json> <CRYSTAL_HOLLOWS.json>
  src/main/resources/assets/skyglass/data` (Lizenz als `mining_graphs.LICENSE.txt` daneben).
  Die Farming Islands (Mushroom Desert, 1.59.39) sind eine eigene Datei: `python -I tools/shrepo_mines.py --farming
  <THE_FARMING_ISLANDS.json> src/main/resources/assets/skyglass/data` → `farming_graph.json.gz` (Lizenz als
  `farming_graph.LICENSE.txt` daneben).
  Der Spider's Den (6.12.2026, Wegnetz und die 28 Relics, Tag `SPIDER_RELIC`): `python -I tools/shrepo_mines.py --spider
  <SPIDER_DEN.json> src/main/resources/assets/skyglass/data` → `spider_graph.json.gz` (Lizenz als `spider_graph.LICENSE.txt` daneben).
  Quelle: `github.com/SkyHanniStudios/SkyHanni-REPO`, `constants/island_graphs/SPIDER_DEN.json`.
  Die Glacite Tunnels (7.12.2026, Wegnetz und die Stellen der Erze und Edelsteine, Tag `grind_ores`): `python -I tools/shrepo_mines.py --tunnels
  <GLACITE_TUNNELS.json> src/main/resources/assets/skyglass/data` → `tunnels_graph.json.gz` (Lizenz als `tunnels_graph.LICENSE.txt` daneben).
- `shrepo_islands.mjs` (15.12.2026) – dasselbe für Hub, Park, Galatea, Torrhus Canyon, Jerry's Workshop, Rift, Safari, The End, Crimson Isle, Gold Mine, Dungeon Hub, Bayou und Lotus Atoll (Wege und NPCs für
  `/sg npc`): `node tools/shrepo_islands.mjs tools/data/raw/shrepo src/main/resources/assets/skyglass/data` → `island_graphs.json.gz` (Lizenz als
  `island_graphs.LICENSE.txt` daneben). Quelle wie oben, `constants/island_graphs/<NAME>.json`, lokal als `island_graphs_<NAME>.json`.
- `neu_hotm.py` – rechnet die HotM-/HotF-Kostenformeln des NEU-REPO (MIT) in Tabellen um (`hotm_costs.json`).
  `python -I tools/neu_hotm.py <master.zip> src/main/resources/assets/skyglass/data` (Lizenz als `hotm_costs.LICENSE.txt` daneben).
- `aetherion_pack.py` – baut aus dem Aetherion-Paket des Besitzers den öffentlichen Download (`Aetherion-<version>.zip` + `.sha256`),
  den SkyGlass bei „Use Aetherion“ lädt, und druckt die Zeilen für `packs/Aetherion.java`.
  `python -I tools/aetherion_pack.py <AETHERION.zip> <ausgabe-ordner>`; hochladen wie in `docs/WORKFLOW.md` beschrieben.
- `data/forge_recipes.json` – Ergebnis (203 Items). Format in `docs/FORGE-PLANNER-SPEC.md`. Lizenz: `data/neu.LICENSE.txt`.
- `icons/signs.html` – die kleinen Symbole des Scoreboards und der HUD-Karten (weiß, 32 px, 8 Spalten; Reihenfolge = `ui/Signs`). Bogen neu malen:
  `node tools/site/render.mjs tools/icons/signs.html src/main/resources/assets/skyglass/textures/gui/signs.png 256 256 --scale 1 --clear --wait 300`.
