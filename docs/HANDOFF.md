# Übergabe: Stand des Projekts (27.11.2026, Version 1.56.9)

## Kurzfassung

- ~42.000 Zeilen Java in `src/main/java/dev/skyglass`, 26 Mixins, Version **1.56.9**.
- **Git + GitHub** seit 27.11.2026: Repo `Noxtryn/skyglass`, **privat bis zum Launch** (26.12.), Branch `main`. GitHub Actions
  baut jeden Push; ein Tag `vX.Y.Z` legt das Release an (`docs/WORKFLOW.md`).
- **Redesign läuft** („Außen einfach, innen viel wert“, Plan bis 2.0 in `docs/REDESIGN.md`): 1.47 Einstellungen-App, 1.48
  Aufräumen (nur Glassy + SkySupra; Funktionen als `feature` mit `essential`/`recommended`; Haupt-Schalter je Insel/Skill; „What
  do you play?“; Karten nur an ihrem Ort), 1.49 eine Vorlage für die HUD-Karten (`ui/Widget`), 1.50 Sacks-Panel neben dem Sack-Menü
  (gleich groß wie das Menü, Suche, „This sack / All“, Mausrad), 1.51 Cupertino-Theme (das „Apple-Theme“), 1.52 Basis-Features
  (`inventory/RecipePanel` R/U mit Bestand aus `planner/Stock`, `inventory/QuickNav`, `inventory/WikiLookup` F4, Fähigkeit bereit in
  `combat/Cooldowns`, `events/EventReminders`, `events/Reminders` = `/sg remind`, FPS-Schalter in `ClientLevelMixin`,
  `ScreenEffectRendererMixin`, `EntityRenderDispatcherMixin`). Nächste Kandidaten (Recherche 27.11.): Minion-Helfer, Accessoires/
  Magical Power, eigene Befehls-Tasten + Aliase, Trank-Timer, Pet-XP, Chatzeile kopieren; dann die Insel.
- 1.53 Extras: `inventory/ItemBrowserScreen` (+ `RecipeView`, geteilt mit `RecipePanel`), `inventory/MenuSearch` (Strg+F),
  `inventory/PageFlip`, `inventory/SlotMarks` (Fuel-Leiste, Amboss-Paare, Such-Abdunkeln; aus `AbstractContainerScreenMixin` und
  `HudMixin`), `inventory/MinionCard`, `inventory/TradeAlerts` (aus `Alerts.onChat`), `chat/Aliases` (`ClientSendMessageEvents.
  MODIFY_COMMAND`; `/sg alias|unalias|bind|unbind|binds`), andere Spieler (UUID-Version 4) / XP-Kugeln ausblenden. Auf Hypixel
  ungeprüft: Seitentitel „Next Page“/„Previous Page“, Bazaar-/AH-Zeilen, Minion-Menütitel „<Name> Minion <römisch>“, Fuel-Zeile.
- 1.54 Accessory Power (Hypixels neuer Name für Magical Power): `inventory/Accessories` liest jede geöffnete Seite der Accessory
  Bag (Titel „Accessory Bag (n/m)“, gemerkt in `accessoryBag` je Seite), rechnet die AP (Wiki-Tabelle: Common 3 … Mythic 22,
  Divine 28; Hegemony ×2; je Familie nur das Beste) und baut Missing / Upgrades / Recomb; `inventory/AccessoryPanel` zeichnet das
  Panel links neben dem Menü, ein Klick ruft `RecipePanel.open`. `data/PetXp`: Pet-XP im Tooltip (aus `petInfo.exp`, sonst Level +
  Fortschrittszeile; die Level-Zahl im Slot gab es schon: `gui/SlotText`). Daten: `accessories.tsv` + `pet_levels.json` aus dem NEU-REPO
  (`tools/neu_accessories.py`). Auf Hypixel ungeprüft: Bag-Titel mit Seitenzahl, Lore „… ACCESSORY“, `rarity_upgrades`,
  Pet-Fortschrittszeile.
- 1.54.1 Critter Safari (`foraging/HuntingEsp`): Critter zeigen seit Juli 2026 keine HP mehr – die ESP erkennt sie jetzt an der Art
  (jeder Mob ohne Spieler/NPC/Rüstungsständer im Safari; Safari = Insel, Ort oder Board-Zeile „Captured Mobs“), Farbe aus dem
  Namensschild (Seltenheit), SPARKLING rosa; Marken leben 1 s weiter, 2 s Gnade bei Board-Lücken. Wurflinie mit Kamera des Frames
  (`partialTick`), Breite `capsuleLineWidth`, Ziel 6 Frames gehalten. Ungeprüft auf Hypixel; Wurfphysik (Speed 1,5, Gravity 0,03)
  nicht bestätigt – einstellbar. **Der Besitzer will keine Dev-Client-Starts mehr** (testet selbst). Ein Auto-Safari-Makro wurde
  abgelehnt (Hypixel-Regeln + Projektregel „Nie: Makros“).
- 1.54.2 `foraging/SafariEsp`: Blöcke im Safari durch Wände (volle Bienenstöcke = Honeybug, `BEE_NEST`/`BEEHIVE` Honig 5; Bodenfunde
  = `TRIPWIRE`; Glocken = `BELL`; Lagerfeuer nur bei „Cold“ auf dem Board; Vogelhäuschen fest bei -1, 90, 44 laut Wiki). In
  `HuntingEsp` zusätzlich `FallingBlockEntity` (Duplico?) und SPARKLING-Momente. Offen, weil Blocktyp unbekannt: Rockmite-Hügel (20),
  Snoozle-Wände (5), Gemzie-Sockel, Doomspiral-Ritualort – dafür `/sg dump nearby` (`Dump.nearby()`: Entities 24 Blöcke mit Namen,
  Farben, Ausrüstung, Displays; seltene Blöcke 12 Blöcke). Fakten zum Safari: Wiki-Seiten „Critter Safari“, „Critters“, „Honeybug“.
- 1.54.3 Safari-Guide (kein Makro – der Besitzer spielt selbst): `foraging/SafariData` (37 Critter: Biom, Seltenheit, Fundort,
  Fangchance/Pity laut Wiki), `SafariRun` (eine Runde: gefangene Arten aus den eigenen Fangzeilen im Chat, Capsules/Quest-Items aus
  dem Inventar, „Captured Mobs“ vom Board, Titel bei 10/5 min, „Out of capsules“, Wumpa; HUD-Karte „safari“), `SafariGuide` (Pfad
  über `Navigator.follow` + `plain` zum nächsten fehlenden Critter, Biom zuerst, dann volle Stöcke/Bodenfunde/Vogelhäuschen; Taste
  `@safariGuide`), `HuntingEsp.aim` (Vorhalte-Punkt: `leadDirection` löst p + u·v·S(k) − g·T(k) = Critter(k)), dicke Kästen
  (`espLineWidth` 6, Bogen 7 über Migration rev 6). Bienenstöcke: nur voll, nach Schlag/Klick (`AttackBlockCallback`/
  `UseBlockCallback`) aus. Bodenfunde: Fäden gruppiert (Abstand ≤ 2) auf Kopf/Block darunter, auch Faden-Entities. Ungeprüft:
  Fangzeilen-Format, Inventar-Namen der Quest-Items, ob Capsules als Stapel im Inventar liegen.
- 1.54.4 Foraging: `Foraging.hideTreeAnimation` (fallende Stämme, Stamm-Displays nahe dem zuletzt geschlagenen Stamm, über
  `EntityRenderDispatcherMixin`) + `Foraging.keepLog` (nur Achsen-Wechsel eines Stamms wird in `ClientLevelMixin` verworfen),
  `LassoHud.reelBanner` (REEL oben), Stamp mit echtem Mob-Namen statt „PHANTOM“, Fullbright (`LightmapRenderStateExtractorMixin`,
  `require = 0`), Wallet „last seen“ nur Purse/Bits. Mods des Besitzers: **Sodium** (eigene Chunk-Meshes – Eingriffe in
  `SectionCompiler` wirken dort nicht) und **Zoomify** (keine eigene Zoom-Taste nötig).
- 1.54.5/1.54.6 Galatea: Baum-Tags durch Wände (`Foraging.trees`), gefallene Mobs glühen (`Foraging.glowColor`, im Glow-Kreis von
  `EntityMixin`/`MinecraftMixin`), `HuntingEsp` markiert in Torrhus + Moonglade jeden Mob (kein HP-Tag nötig), `foraging/GalateaInfo`:
  Wetter aus UTC (Moonfall :35–:55, Gewitter wenn Stunde % 3 == 2), Honeyhive-Timer (Klick + „You stick your hand into the honeyhive
  and feel around...“, `honeyhives` in der Config), Helix-Reihenfolge (STRIPPED_BIRCH_WOOD vor STRIPPED_MANGROVE_WOOD), Veilshroom
  (55 s), Huntraps aus `tab.kv["full traps"]` (ohne `touched`), Contest-Bracket. Recherche-Quelle der Texte: SkyHanni-REPO
  `regexesModern.json` (MIT). Noch offen aus der Recherche: Beacon-Löser (GUI „Current color/pitch/speed“), geschützte Bäume und
  Hideonleaf-Route (bräuchten SkyHanni-REPO `island_graphs`, Download nur mit Ok), Tempel-Rätsel.
- 1.54.7: Foraging-Seite in Gruppen (Trees, Galatea, Hunting, Shards, Critter Safari), Tree Gift als eine Chatzeile
  (`Foraging.compactGift`, vor dem Zeilen-Split in `ChatPipeline.onAdd`), Lottery/Gifts auf der Karte, `/sg hives`, Beacon leer.
- 1.55.x Daten-Features: `inventory/ShopValue` (jede Währung „N Bits/Copper/Motes …“ in der Lore → Coins pro Einheit; Ironman = NPC;
  Bits → Booster Cookies mit Fame-Rang aus „Fame Rank:“), `EnchantColors` blendet unter Enchants alles bis zur Leerzeile aus,
  Tuning-Punkte (`MenuData.statsTuning` „Stat has: N points“, `perPoint`-Tabelle, freie Punkte; Board zeigt „pts“ und „AP“),
  `Prices` merkt `upgrade_costs`/`salvages` aus der Itemliste → Tooltip „Next star / To 5 stars / Salvage“, `foraging/HuntingBox`
  („Owned: N Shards“, „Syphon N shards to level up!“). Recherche-Liste weiterer Daten-Features (Kat-Planer, HotM/HotF-Planer,
  Essence-Shop „to max“, Composter, Feuer-Sales, Bingo, Jacob-Kalender): siehe Bericht in der Sitzung vom 27.11.; NEU-Daten dafür
  liegen im Zip (essenceshops/hotmlayout/hotflayout).
- 1.55.2: SkyHanni-REPO-Daten (MIT, `tools/shrepo_spots.py` aus `island_graphs/GALATEA.json`, `TORRHUS_CANYON.json`,
  `FameRank.json`, `Garden.json`): `foraging_spots.json` (Schutzbäume, Hideonleaf-/Hideonsun-Spots, Honeyhives = begehbarer
  Graph-Knoten neben dem Ort), `fame_ranks.json`, `composter.json`. `foraging/ForagingSpots` (Schutzbaum-Label + Titel beim Schlag
  auf ein Log im Umkreis von 7 Blöcken, nichts blockiert; `/sg hideonleaf|hideonsun`, Taste `@hideouts`: Route, Spot gilt nach
  5 Blöcken als geprüft), `GalateaInfo.routeToHive` kennt alle 8 Torrhus-Hives (geplündert = Timer im Umkreis von 8 Blöcken),
  `garden/ComposterCard` (Menü „Composter“, rechts daneben; Matter der verzauberten Formen über Ein-Zutat-Rezepte aus
  `ForgeData`), `ShopValue.bitsPerCookie` liest `fame_ranks.json`. Auf Hypixel ungeprüft: wie nah die Graph-Knoten an Baum/Hive
  liegen, Menütitel „Composter“, ob der Composter alle so berechneten Formen annimmt.
- 1.55.3: `Prices` merkt `gemstone_slots` (Kosten je Slot, Münzen getrennt) und `prestige` (nächstes Teil + Kosten) aus der
  Itemliste → `PriceTooltip.gemSlots` (offen = `gems.unlocked_slots` im Item, „have“ aus `planner/Stock`). Chatzeile kopieren:
  `GlassChatAccess.handleMessage` meldet die Zeile unter der Maus (Vanilla gibt „hovered“ zurück), `ChatScreenMixin` →
  `GlassChat.copy` bei Strg+Linksklick (nur mit Glas-Chat). Auf Hypixel ungeprüft: Slot-Namen in `unlocked_slots`
  (Annahme `AMBER_0`, `COMBAT_1`), ob Hypixel `prestige` für alle Kuudra-Teile liefert.
  Tooltip-Ebene: Karten/Knöpfe neben Menüs über `gui/UnderTooltip.register(screen, …)` statt `ScreenEvents.afterExtract`
  (Fabric feuert erst nach `extractDeferredElements`, der Tooltip liegt in einer eigenen Ebene = `nextStratum`); `ScreenMixin`
  ruft `UnderTooltip.fire` direkt davor (require 0; ohne Mixin zeichnet Fabrics Event wie vorher). Neue Menü-Karten immer so.
- 1.55.4 Commission-Guide (Wunsch des Besitzers): keine „kleine Vene → nächste Vene“-Regel mehr (`SMALL_VEIN` weg). Angekommen =
  Bereich: kein Pfad, solange `OreScan.area()` (alle Blöcke des Materials inkl. Scheiben und innere, Umkreis `AREA_R` 48, gezählt
  in den Chunk-Ringen ≤ 3 jedes Scan-Durchgangs) ≥ `AREA_MIN` 15; gewertet nur ein Durchgang, der nach der Ankunft begann
  (`areaFresh`). Darunter `newArea`: 16er-Zellen der freiliegenden Funde, nächster Ort > 48 Blöcke entfernt mit ≥ 15 im Umkreis
  (sonst der reichste mit ≥ 5), `goalArea` bis zur Ankunft fest. Pfadfinder: Block-Cache je Suche (`kinds`), `MAX_NODES` 60k,
  `WEIGHT` 1.4, Reichweite für Blockziele 4,5; Navigator 4 ms/Tick in den ersten 2 s ohne Pfad. Scan: 3 Chunks/Tick.
  Auf Hypixel ungeprüft: ob 15/48 sich gut anfühlt, wie schnell der Pfad jetzt kommt.
- 1.55.5 `mining/FossilSolver`: Formen der 6 Excavator-Fossilien (Spielfakten, aus dem Formen-Bild im Hypixel-Forum
  „Fossils and the pets“ pixelgenau ausgelesen, Kachelzahlen = Wiki „Minimum Charges“), Drehungen (Tusk auch gespiegelt;
  Rückfall: alle gespiegelt), Gewicht je Lage 1/(6·Lagen der Art). Menü „Fossil Excavator“, 6 Reihen, Erde = brauner
  Pane mit Namen oder „Dirt“, Fossil = Name „Fossil…“ oder Lore „Fossil Excavation Progress“; Größe = Fundzahl·100/Prozent.
  Markierung über `AbstractContainerScreenMixin.extractSlot`, Karte über `UnderTooltip`. Simulation über alle 232 Lagen:
  Ø 13,8 / max. 19 Klicks. Auf Hypixel ungeprüft: Item-Namen der Kacheln, wo die Prozent-Zeile steht. WikiLookup →
  Community-Wiki (offizielles Wiki seit Juli 2026 zu).
- 1.56.0 Mining II (Wunsch: alles Machbare aus Skyblocker/SkyHanni/CHUD/MiningQOL/PingOffsetMiner/Scatha-Pro/Pristine;
  Nebula und Polinex sind Makro-Clients → nichts davon). Neu: `mining/OreEsp` (22 Sorten in 4 Gebieten, Spalten-Scan,
  Formen im Hintergrund-Thread über `BlockEsp.shapeOf`, `changed` aus `ClientLevelMixin`; Config `oreEspOn/oreEsp/oreEspRange`,
  Titanium-Pop), `mining/BreakTimer` (misst je Blocksorte, grün = Zeit minus Ping; HUD-Element „breaktimer“),
  `mining/ColdMeter` (Rate aus Board-Kälte, Titel -50/-75/-90, Frost-Rand; ETA in der Board-Zeile),
  `MineshaftEsp.corpseLabels` (Schlüssel + Bestand), `mining/WormTracker` (Spawn-Zeile „You hear the sound of something
  approaching...“, Name über dem Mob → Scatha/Worm, Cooldown 30 s, Pets, Würmer im Umkreis 30 mit Titel bei `wormCap`),
  `SlotMarks.commissionDone` (Lore „COMPLETED“/„Click to claim“), `SlotText` Perk-Stufe („Level N/M“) in HotM/HotF.
  `mining/NucleusHelper` (Tab-Widget „crystals“: Not Found / Not Placed / Placed; Bundle-Zeile; `/sg nucleus`), `mining/DwarvenHelpers`
  (Fetchur 12 Rätsel aus dem Community-Wiki; Puzzler ab Glowstone 181/195/135, Annahme ▲ = +z, ◀ = +x – ungeprüft; Lift Operator
  x 45.5/z 15.5, Y 150/121/101/66/38/13; `/sg lift`). Fakten-Stand 27.11.: Worm heißt „Stoneworm“, Seecreature-Cap 10/Spieler,
  Gem-Stärken seit 3.11. neu (Ruby 2500, Topaz 3500, Jasper/Tunnel-Gems 4000), Hypixel zeigt bei -90 Kälte selbst „FROSTBITE!“.
- 1.56.1: Fossil-Solver rahmt nur noch `best`; Superpairs `Experiments.rngItem` (RNG-Meter-Liste des Community-Wikis,
  Config `pairsRngOnly`); `PriceTooltip.untouched()` = Loadouts-Menü → PriceTooltip, EnchantColors und ShopValue fügen dort nichts hinzu.
- 1.56.2 `nav/IslandGraph`: SkyHanni-REPO `constants/island_graphs` DEEP_CAVERNS/DWARVEN_MINES/CRYSTAL_HOLLOWS (MIT,
  `tools/shrepo_mines.py` → `mining_graphs.json.gz`: Knoten, Nachbarn, benannte Orte), Dijkstra vom nächsten Knoten, Route = Navigator-
  Ziel ein paar Knoten voraus (`follow`). `Areas.find`/`guideTo` fallen darauf zurück; `/sg deep` (Rhys), Nucleus-Plätze („Jade Crystal“).
- 1.56.3 `mining/HotmCalc`: NEU-REPO `constants/hotmlayout.json`/`hotflayout.json` (MIT) → `tools/neu_hotm.py` wertet die Lisp-
  Kostenformeln aus (`level` = aktuelle Stufe, abgerundet) → `hotm_costs.json`. Tooltip im HotM/HotF-Menü (Lore „Level N/M“),
  Karte über `UnderTooltip` (Tokens per Lore „Token(s) of the Mountain: N“, Powder aus Lore oder Tab „Powders“). Ungeprüft: Lore-Texte.
- 1.56.4 Grundlagen I aus `docs/GAP-LIST.md` (Lücken gegen SkyHanni/Skyblocker, Top 40 oben): `FairySouls` + NEU `fairy_souls.json`
  (Inselnamen = `Island.display`), `ChatSuggest` `/gfs`, `ItemLock.sellingMenu` (NPC-Shop-Lore, „Salvage“, Trade „You …“).
- 1.56.5 Dungeon-Solver (vom Besitzer am 27.11. ausdrücklich gewünscht, „mit Solvern“): `dungeon/Terminals` (Menütitel; Panes,
  Order, Letter, Color; geklickt = Glint), `dungeon/Weirdos` (6 Wahrheitssätze, Truhe im Umkreis 2 des NPC-Namens). Ungeprüft auf
  Hypixel: Menütitel und Item-Zustände der Terminals; „Same color“ und „Click on time“ fehlen noch.
- 1.56.6 `dungeon/LeapOverlay` (Titel „Spirit Leap“/„Infinileap“; Klassen aus allen Tab-Zeilen „Name (Klasse …)“, „(DEAD)“).
- **1.56.7 Aufräumen (Kurswechsel des Besitzers am 27.11.):** keine Dungeon-Features, keine neuen HUD-Karten, Moments archiviert.
  `GlassConfig.moments` (false) → `LuckShow.off()` sperrt big/pet/skyblockLevel/quick/stamp/flash/pop/line; `LuckShow.alert` (handeln
  nötig) und `LuckShow.say` (Antwort auf eigene Taste) sind keine Moments; `LuckShow.on()` für Stellen mit Titel-Rückfall
  (Alerts-Drops, FishingExtras, RareCatchFx, TrophyShow); `MiningFx.on()` hängt mit dran, der Mineshaft-Hinweis läuft über `shaftPortal`.
  Config `rev 7` (Moments aus, drei Dungeon-Solver aus). `GlassTab`: Spalte ab Index 80 nur mit Titelzeile. `Foraging.treeTitle` als
  HUD-Element „treetitle“ (`treeGiftTitle`, `treeTitleSize`). `HuntingEsp.chosen` + `huntMobs`/`huntMobsNew`, Liste in den
  Einstellungen über `Catalog.stale()/rebuild()/page()` (SettingsScreen merkt sich die Seite per Titel). `mining/HotmCalc` ohne Karte.
  Offen (Workflow am Nutzungslimit abgebrochen): Config komplett neu sortieren, HUD-Bestand prüfen, Fehlersuche in den Features seit
  1.55.2, genaue Liste der Daten-Features (`docs/DATA-FEATURES.md` gibt es noch nicht).
- **1.56.8 Aufräumen II:** `Catalog` neu sortiert (Skript-gestützt, Optionen unverändert verschoben): Mining nach Ort, Unterseiten
  „Ore & gemstone ESP“ und „Hunting ESP: which mobs“ (`huntMobControls`/`huntMobList`), Trees in drei Gruppen, Helpers in drei Gruppen.
  Karten standardmäßig aus: `nucleusCard`, `wormCard`, `fossilCard`, `shopValueCard` (neu), `huntingBox`, `composterCard` (rev 8).
  FPS-Korrekturen: `FairySouls.isFound` ohne Allokation, `SlotMarks.commScreen`, `PriceTooltip.untouched` je Screen, `NucleusHelper.PLACES`,
  `DwarvenHelpers` Label-Cache, `Experiments.RNG_SEEN`, `IslandGraph` Namen klein vorab, `BlockEsp.Shape` mit fertigen `Vec3`,
  `OreEsp` nächste Spalten zuerst, `MAX_CELLS` 3000. Noch offen: Dungeon-Klassen `Terminals`/`LeapOverlay` rechnen je Slot und Frame
  (standardmäßig aus), `GalateaInfo.emit` parst Hive-Schlüssel je Frame; genaue Daten-Feature-Liste (`docs/DATA-FEATURES.md`).
- 1.56.9: `LassoHud.hides` (über `EntityRenderDispatcherMixin.shouldRender`): Hypixels Lasso-Tag über dem Mob wird nicht gezeichnet,
  solange das HUD ihn zeigt (`lassoHideTag`). Ungeprüft: ob der Balken und „REEL“ derselbe Rüstungsständer sind.
- Alle Versionen und was sie enthalten: `README.md` (neueste oben). Feature-Abgleich mit Skyblocker/SkyHanni:
  `docs/FEATURES-MAP.md`. Grobe Roadmap: `docs/ROADMAP.md`.
- Alles wurde nur im **Dev-Client** getestet (Testwelt + nachgebaute Hypixel-Menüs/Chatzeilen/Scoreboards), **nicht auf
  Hypixel**. Der Nutzer testet live und meldet Fehler.

## Was es schon gibt (Überblick)

| Bereich | Inhalt |
|---|---|
| Look | **Themes** (Glassy/Solid/Classic/Minimal; mit eigenen Formen SkySupra/Bare/Block, `gui/Theme`, auch Item-Tooltips), Glas-HUD, Scoreboard (3 Stile, Module je Insel), Tab-Liste, Chat (Kompaktierung, Filter, Kanäle), Tooltips, Menü-Restyle, HUD-Editor, Einstellungsbildschirm mit Suche, Effects-Stufe (Aus/Minimal/Voll), ESP-Reichweite |
| Items | Preise (Bazaar, BIN, NPC) in Tooltips, Wert-Schätzung, Truhen-Wert, Museum, Item-Lock, Rarity-Kacheln, Suche AH/BZ/Museum, Schild-Rechner, Reforge-Helper beim Blacksmith (Ziel-Reforge, Stein-Schutz, Roll-Kosten) |
| Storage/Sets | Storage-, Wardrobe-, Equipment-, Loadout-Overlays |
| Mining | Commission-HUD + Guide (Pfad zum nächsten Ziel, Adern ≤ 10 überspringen, an der Ader verankert seit 1.43.1, Edelstein-Farben aus Texturpack), Crystal-Hollows-Karte + Strukturen, Solver (Metal Detector, Wishing Compass), Powder-Chests, Mineshaft-ESP (Fossilien, Leichen), Pristine-Karte, Mining-Momente, **Ghost-Grinding im Mist** (`combat/Ghosts`: Karte mit /h, seit Sorrow, Bag of Cash, MF, Combo; Geister-Umrisse; Drops fliegen ins Inventar über `gui/DropFly`) |
| Slayer | Boss-Karte, Session-Karte, Boss-ESP, Minibosse, Mechaniken (Säule, Eier, Pups, Köpfe, TNT), Kill-Zeiten + Bestzeiten, Level-ups, Drops |
| Fishing | Sea-Creature-Dashboard, Bite-Alarm, Trophy-Fish-Show/-Sammlung, Lootshare/Totem-Ringe, Hotspots, Geysir-Viereck (Steaming-Hot Flounder) |
| Foraging/Hunting | Foraging-Karte, Shards, Lasso, Capsule-Flugbahn, Hunting-ESP |
| Garden | Pests (ESP, Plots, Pfad), Visitors, Farming-Karte |
| Dungeons/End/Events | Starred/Key-ESP, Reward-Chest-Profit, Zealots, Dragon, Diana, Crimson-Alerts, Hoppity's Hunt + Chocolate Factory, Rift-Zeitwarnungen |
| Navigation | A*-Pfadfinder, Wegpunkte, Fairy Souls, Teleport-Vorschau + Smooth-Teleport |
| Tracker | Pickup-Log, Profit-Tracker (mit `Tracker.perHour(id)` für Sammelraten), Sacks-Wert |
| Planer | Dashboard `/sg dashboard` (Paket `planner`), drei Tabs: **Forge planner** (Baum, Materialien, Forge-Zeit mit Slots, Schritte), **Ironman** (Ziele + Vorlage „Maxed mining gear“, HotM/Powder/Commissions heute/Forge-Slots, fehlende Materialien mit Restzeit, Schritte, Forge), **Todos** (automatisch + eigene, täglich, sortieren per Ziehen) und HUD-Karte „Today“. „have“ = gesehen (Sacks, Inventar, Storage) + von Hand (`extra`), bei Rohstoffen hochgerechnet über kompaktierte Formen. Alle ~9.000 Items / ~3.000 Rezepte (Forge, Crafting, NPC-Shop) aus `items.json.gz` |

## Offene Aufgaben (in dieser Reihenfolge)

### 1. Forge-Planer, Ironman-Planer, Todos – erledigt (1.43.0, 1.44.0)
Spezifikation `docs/FORGE-PLANNER-SPEC.md` ist umgesetzt. Abweichungen/Grenzen:
- Forge-Slots kommen aus dem **Tab-Widget „Forges“**, nicht aus dem Forge-Menü (Menü-Lore-Formate unbekannt). Format im Code
  tolerant (`Ironman.readForge`): ` 1) Name: 3h 4m`, `EMPTY`, `Ready`/`DONE`.
- Anzahl Forge-Slots und Quick Forge stellt der Nutzer von Hand ein (nicht aus HotM gelesen).
- Sammelrate für die Restzeit nur, wenn der Profit-Tracker das Material ≥ 5 min gezählt hat.
Rezeptdaten: `src/main/resources/assets/skyglass/data/items.json.gz` (alle Items, erzeugt mit `tools/neu_items.py` aus dem
NEU-REPO-Zip, siehe `docs/WORKFLOW.md`).

### 2. Masterplan (docs/MASTERPLAN.md)
SkyGlass 2.0 erscheint am 26.12.2026 auf GitHub. Entschieden (27.11.): Name bleibt SkyGlass, ESP bleibt drin (eine Version,
offen als Cheat gekennzeichnet), nur GitHub, nur Minecraft 26.2, MIT, Repo privat bis zum Launch. Rollen: geplant ohne
Bezahlung (Abzeichen über `roles.json`), noch nicht bestätigt. Preise bleiben bei hysky.de (Skyblocker-Dienst,
Entscheidung 27.11.; Rückfälle sind drin). Vor dem Launch: ESP-Hauptschalter, persönliche Notizen aus CLAUDE.md vor dem
Öffentlich-Schalten in eine lokale Datei.

### 3. Als Nächstes: Redesign (docs/REDESIGN.md)
- Phase 2 (1.48.0): **Insel** – `Titles`/`LuckShow`/`DropFly` zeichnen über eine Pille oben in der Mitte (kompakt ↔ groß,
  Warteschlange mit Priorität), Live-Aktivitäten (Forge fertig in …, Boss-Leben, Commission-Fortschritt, Timer); Seite
  *Notifications* steuert sie. Die ~100 Aufrufe bleiben, nur die Zeichnung wandert.
- Phase 3–6: Widgets (eine Vorlage für alle 27 HUD-Karten, Smart Stack, Bearbeiten-Modus), Scoreboard/Tab-Liste, Overlays +
  Suche überall, Kern (Events/Context/Module, Leistungs-Seite).
- Phase 7 (2.0): Garden (Crop-Milestone-ETA, Rancher's-Boots-Speed-Presets), Carnival, Kuudra, Dungeon-Karte, Rift-Enigma-Souls,
  Hoppity-Ei-Ortung.

## Auf Hypixel noch unbestätigt (bei Fehlermeldungen hier zuerst schauen)

- 1.48-Umstellung: Die Migration (`rev` 4) schreibt `config-before-1.48.json` und schaltet alle Funktionen auf „nötig“; „Bring Back
  My Old Features“ stellt sie aus der Sicherung wieder her. Nur im Dev-Client geprüft. Orts-Regeln der Karten hängen an
  `BoardReader.island()` (Tab-Zeile „Area:“): Sacks-Karte zu Hause/Hub oder 2 min nach „[Sacks]“, Diana nur im Hub, Hoppity 10 min
  nach einer Ei-Nachricht, „Today“ zu Hause/Hub/Minen, Inventar-Panel nur auf SkyBlock.

- Reforge-Helper: Menütitel „Reforge Item“, Kostenzeile „… Coins“ im Amboss-Lore.
- Chocolate Factory: Mitarbeiter-Lore („Cost“ + nächste Zeile „N Chocolate“), Schokoladen-Item in der Mitte (Name = Menge).
- Rift: Zeile „Time Left: 12m 59s“ im Scoreboard.
- Geysir-Viereck: Partikel CLOUD, Spread 0.1/0.6/0.1, Speed 0.05; Lava-Oberfläche wird gesucht (Fallback 117.9).
- Hoppity-Texte, Shard-/Tree-Gift-/Treasure-Texte: aus SkyHanni-REPO-Regexen.
- Forge-Planer: Rezepte, Mengen und Forge-Dauern sind der Stand des NEU-Crawls. Weicht etwas vom Spiel ab (Patch),
  `tools/neu_forge_crawl.py` neu laufen lassen.
- Ironman: Tab-Widget „Forges“ (Zeilenformat, s. o.); Commission-Zählung über die Chatzeile „<Name> Commission Complete!“;
  Sack-Namen → IDs (`Stock.idOfName`: Forge-Daten-Namen, Edelstein-Regel „Rough Ruby Gemstone“ → `ROUGH_RUBY_GEM`, sonst
  `Sacks.idFor`); Storage-Seiten zählen über die SkyBlock-ID im `custom_data`.
- Themes (1.45.0): Minecrafts eigene Menüs (Buttons, Listen, Toasts) folgen Dichte/Farbe/Radius des Themes; im Spiel nur im
  Dev-Client angesehen. NPC-Shop-Rezepte aus NEU (Kosten in Coins + Items) – Preise können sich mit Patches ändern.
- Einstellungen-App (1.47.0): nur im Dev-Client bedient (Seiten, Suche, Unterseite, Pop-up, Dialog, Tasten, Themes Glassy/
  SkySupra/Block). Bei anderen GUI-Scales (3, 4, Auto) noch nicht angesehen – das Fenster passt sich an (max. 720 × 460), die
  Sidebar scrollt.
- Themes mit eigenen Formen (1.46.0): SkySupra/Bare/Block nur im Dev-Client angesehen (HUD, Scoreboard, Tab-Liste, Commissions,
  Tooltips). Vom SkySupra-Jar wurden nur Metadaten, Asset-Liste und zwei Bilder angesehen – nichts dekompiliert, nichts übernommen.
- Ghosts (1.46.0): Chatformate aus SkyHanni-REPO („RARE DROP! … (+N% ✯ Magic Find)“, „The ghost's death materialized … coins from
  the mists!“, „Your Kill Combo has expired! …“); „im Mist“ = Ort im Scoreboard enthält „the mist“; Kills aus der Tab-Zeile
  „Ghost 17: 2,345/3,000“ (bei „MAX“ oder ohne Widget: jeder neue Combat-XP-Gewinn in der Action-Bar = ein Kill); Geister =
  Creeper im Mist (Umriss für jeden Creeper in `espRange`). Alles nur im Dev-Client mit nachgestellten Zeilen getestet.
- Commission-Guide (1.43.1): Verankerung an der Ader per Live-Suche (Radius 3 um den Anker, 5 um den Spieler) – Verhalten bei
  Edelstein-Respawn im Spiel nicht beobachtet.

## Bekannte Eigenheiten

- Auf Hypixel kommen Lore-Zeilen evtl. mit `§`-Codes → beim Parsen immer `Rx.noCodes(...)` verwenden.
- Seitenkarten neben Menüs (Reforge, Chocolate Factory) werden im Hook `extractTooltip` HEAD gezeichnet
  (`AbstractContainerScreenMixin`), damit Tooltips darüber liegen.
- Config-Migrationen: `GlassConfig.rev` (aktuell 3). Neue Standardwerte für bestehende Nutzer nur über eine neue `rev`-Stufe.
- `planner.json`: 1.43.0 hatte `have` (Handeinträge = alles); beim Laden wird das zu `extra` (von Hand, zusätzlich zum Gesehenen).
- Test-Harness: `SX:<befehl>` führt Befehle direkt auf dem integrierten Server aus (`/tp @p`, `/fill`, `/give` mit
  `custom_data={id:"…"}`) – ohne den Bestätigungsdialog von 26.2, den `X:` auslöst.
- GUI: ein gespiegeltes Quad (negative Skalierung, Ecken im Uhrzeigersinn) wird weggeschnitten. Für Dreh-Effekte deshalb
  `Math.abs(...)` als Breite (wie eine Münze, `DropFly`), für eigene Formen die Ecken gegen den Uhrzeigersinn (`Glass.quad`).
