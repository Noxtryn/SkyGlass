# Übergabe – Archiv (Verlauf 1.43 bis 4.x, Stand der alten Datei)

Die aktuelle Übergabe steht in `docs/HANDOFF.md`. Hier bleibt der Verlauf zum Nachschlagen: was wann gebaut wurde, was auf Hypixel
unbestätigt ist, bekannte Eigenheiten.

## Kurzfassung

- ~42.000 Zeilen Java in `src/main/java/dev/skyglass`, 26 Mixins, Version **1.56.14** (lokal; letzter Release: v1.56.9).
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
- 1.56.10 (lokal gebaut, **nicht released** - der Besitzer will Releases nur noch auf Zuruf): `cookieReminder` aus (rev 9, nicht mehr
  essential), `ServerAlerts` wertet nur noch echte Cookie-Zeilen (`COOKIE_DAYS`/`COOKIE_SHORT`), und nur wenn die Zeile sich ändert.
  Dazu: `SlotText` Modus 3 = Stats Tuning (Punkte je Stat über `MenuData.tuningPointsOf`: „Stat has: N points“, sonst Bonus aus
  „You have: X + B ✎“ / `perPoint`), `PriceTooltip` Museum nur grün/rot (`Museum.known()`), Est. value ohne Teile (`itemEstParts`).
  `SlotMarks.charges` (Lore „Charges: a/b“ als cyan Leiste, auch Hotbar über `HudMixin`, `chargeBar`), `TeleportPreview` nur noch
  Etherwarp (Block-Umriss grün/rot, keine Füllung, Instant-Transmission-Box weg), keine Hintergründe mehr hinter Moment- und
  Drop-Texten (`LuckShow` Stempel/Pops, `DropFly`, `RareCatchFx`, `MiningFx` Loot-Liste).
  **Item-Bilder:** Hypixels Item-Liste hat seit dem Server-Resourcepack bei ~1.350 Items `material: PAPER` + `item_model`
  (`hypixel_skyblock:item/...` oder `minecraft:...`). `Prices` reicht `item_model` an `Icons.learn` weiter; `Icons.build` setzt
  `DataComponents.ITEM_MODEL`, wenn das Modell geladen ist (`hasModel`: Vergleich mit dem „missing“-Modell), sonst das alte Aussehen
  (Kopf mit Skin). `packCheck` leert `BUILT` nach einem Resource-Reload (einmal pro Sekunde geprüft). `Icons.clean(name)` nimmt
  Farbcodes und führende Symbole/Glyphen weg (Sack-Zeilen: „ Fine Onyx Gemstone“) - benutzt in `Icons.idOf`, `Visitors.idOf`,
  `Tracker.onSacks`; alte Glyphen-Schlüssel in `tracker.json`/`sacks.json` werden beim Laden zusammengeführt. `Icons.keyed` für
  Preis-Schlüssel (ENCHANTMENT_…, LVL_…, …_POTION_…). Prüf-Skripte dazu lagen nur im Scratchpad (Abgleich Tabelle ↔ 26.2-Items).
  **Drops:** `dropFly` (ersetzt `ghostFly`): `Alerts.dropOf` → `DropFly.show` (ohne Bild: `LuckShow.say`), `Alerts.dropLineHidden`
  blendet die Chatzeile in `ChatPipeline` aus. **Mist:** `Ghosts.tracking()` → `Tracker.profit` zeigt dann nichts, die Ghost-Karte
  hat eine „Profit“-Zeile; `Ghosts.lowHealth` (15 %, `Titles.holdTop`, `ghostLowHealth`). **Reboot:** `ChatFilter.REBOOT` (an
  `serverCloseTitle` gebunden), `ServerAlerts.WARP_OUT` löst den Titel auch aus der Chatzeile aus.
- 1.56.11 (lokal, nicht released) - Daten-Features I aus `docs/DATA-FEATURES.md`, alles ohne Dump: `gui/SlotText` mit Farbe je Zahl
  (`entry()` → {name, data, mode, label, lore, colour}; `fromData`: `potion_level`, `new_years_cake`, `blocks_walked`,
  (Kuudra-Keys und Rancher-Speed seit 1.56.21 raus); Sterne nur mit `slotStars`; Perk mit Lore-Zeile „DISABLED“ rot), `PriceTooltip.craft` (`itemCraft`, eine Zeile, nicht
  auf Items im eigenen Inventar), `Accessories.status` (Tooltip-Zeile, `cachedBest`/`cachedAll` aus `summary()`), `PetXp` Candy
  (`petInfo.candyUsed`), `SlotMarks.activePet` („Click to despawn!“, `petActiveFrame`), `Dump.current` schreibt die Item-Daten mit.
  **Ungeprüft:** alle NBT-Schlüssel und die Texte „DISABLED“ / „Click to despawn!“ - mit den neuen Dumps prüfen.
- 1.56.12 (lokal): `settings/SettingsScreen` - die Suche tippt nur noch mit Fokus (`searchFocus`; Klick auf das Feld = `H_SEARCH`,
  oder Strg+F). Im Feld: Strg+V (`paste`), Strg+C / Strg+X (ganzer Text), Enter raus, Esc raus + leeren; das × im Feld (`H_CLEAR`
  mit Index 1) behält den Fokus. `Controls.search` bekommt `searchFocus` als „focused“ (Akzent-Rahmen, Cursor).
- 1.56.13 (lokal) - Daten-Features II, wieder ohne Dump: `gui/SlotText` Modi 5 (Accessory Bag: `Accessories.powerOf`, 0 = zählt
  nicht) und 6 (SkyBlock Menu: „SkyBlock Level: [N]“), im Perk-Modus die freien Tokens auf dem Baum-Icon (`TOKENS`: „Token of the
  Mountain/Forest: N“, lila); `SlotMarks.activePet` zeichnet das gehaltene Pet-Item klein in die Ecke (`PetXp.heldItem`),
  `SlotMarks.blank` + `AbstractContainerScreenMixin.skyglass$tipStart` (jetzt cancellable) lassen leere Füll-Tooltips weg,
  `board/DailyBuff` (Chat „New day! Your Sky Mall buff changed!“ + „New buff: …“) → Board-Zeile `hotm:skymall`,
  `EnchantColors` mit `enchantNumbers`. **Wunsch des Besitzers (27.11., erneut):** keine Karte für HotM/HotF, Werte auf dem Icon;
  alles einfacher; Oberfläche Apple-einfach, Code sauber.
- 1.56.14 (lokal) - **Ghosts sichtbar + Seite „Money Making Methods“ (MMM):** `combat/GhostLook` (8 Looks, `ghostLook`, Standard 3 =
  Smoke): `mixin/CreeperRendererMixin` setzt beim Füllen des Render-States `isInvisible`/`isInvisibleToPlayer`/`isPowered` auf false
  und gibt in `getTextureLocation` die eigene Textur zurück; `mixin/CreeperRenderStateMixin` (Duck `combat/GhostState`) merkt „ist
  Ghost“; `mixin/LivingEntityRendererMixin.getModelTint` lässt jeden Ghost leicht atmen. Alle drei Injects mit `require = 0`. Die
  Rauch-Textur (Creeper-Textur als Helligkeits-Maske + Rauschen) wird 10×/s neu gemalt, solange Ghosts gezeichnet werden.
  `Ghosts.emit` Linie zum nächsten (`ghostTracer`), `Ghosts.reach` grüne Striche am Fadenkreuz (`ghostReach`, über `mc.hitResult`).
  Einstellungen: neue Zeilen-Art `Opt.Kind.FOLD` (`Catalog.fold`, Chevron `Symbols.CHEVRON_DOWN`); Seite `mmm` mit `Symbols.DOLLAR`,
  Ghost-Zeilen mit `.when(c -> ghosts())` (offen oder Suche aktiv: `Catalog.searching`). Die Mist-Gruppe ist von der Mining-Seite weg.
  Weitere Methoden kommen als eigene `fold`-Zeile auf dieselbe Seite. **Ungeprüft im Spiel** (Aussehen der Looks, Sichtbarkeit).
- 1.56.15–1.56.28 (lokal): MMM-Gerüst (`mmm/MoneySession`, `MoneyCard`, `MoneyRecords`), Ghost-Münzen (`combat/GhostMoney`), Gems/Shards
  im Ghost-Tracker; Ghost-Looks malen seit 1.56.19 die **Aufladungs-Hülle** (`mixin/EnergySwirlLayerMixin`, Creeper unsichtbar,
  Größe `ghostSize`); Fishing: `fishing/BiteRing` (einziger Ort für Biss-Titel/-Ton/-Ring, nur Hypixels Countdown „1.5“ über dem
  eigenen Köder), `fishing/HookLog` (`/skyglass debug hook`, Würfe nach `config/skyglass/hooklog`), `fishing/HookFix` +
  `mixin/FishingHookMixin` („Smooth bobber“: Hypixel hängt den Köder an ein mitgeflogenes Begleit-Entity - per Recorder belegt);
  Seltene Fänge: `Alerts.rareTitle`, Fangzeilen über `Alerts.lineKey` (nur Buchstaben/Ziffern); Whip-Strahl `combat/WhipBeam`
  (blendet die Peitschen-Partikel aus, Linie durch genau ihre Punkte); ESP standardmäßig Glow (`espBoxes` für Boxen); Board-Zeile
  Effekte `board/Effects` (Tab-Footer); Action-Bar-Rest über den Leisten (`HudBars.keepRest`).
- 1.56.29 (lokal) - **großes Aufräumen** (7 Bereiche geprüft, Fixes je Bereich) plus Vitality/Charge-Karte links (`HudBars.sideBars`,
  HUD-Id `sidebars`). Neue gemeinsame Bausteine, bitte benutzen statt neu zu schreiben:
  - `gui/Titles` hat **zwei Plätze**: `hold/holdTop` (jeden Tick erneuert, 130 ms) und `show/showInstant/showMiddle` (Ereignisse). Wer
    hält, muss jeden Tick halten.
  - `data/SbKey.uuidOf(stack)` (wie `idOf`, ohne NBT-Kopie); `GlassConfig.get().ironman()` ist die eine Ironman-Abfrage; `Rx.noCodes`
    statt `replaceAll("§.", "")` in heißen Pfaden; `ItemUtil.title` für Titel-Schreibweise; `Anim.backOut`; `Fx.band` (Ring als ein
    Element); `GlassKit.pane(g, x, y, w, h, r, alpha)`; `ChatPipeline.plain(c)`; `BoardLayout.heading(id, label)` (Karten über feste Ids).
  - `gui/UnderTooltip` räumt beim Schließen des Screens auf (vorher blieb jedes Menü im Speicher).
  - `GlassConfig.load`: nur eine *fehlende* Datei ist frisch; eine kaputte wird als `config-broken-<Zeit>.json` behalten; `save()`
    schreibt atomar. `readBackup` liest auf die Startwerte des Katalogs. **Neue Felder bekommen bei bestehenden Configs ihren
    Java-Startwert** (gewollt: so kommen neu gewünschte Funktionen beim Besitzer an).
  - Ein Klick = eine Menü-Aktion (SetsOverlay blättert nicht mehr automatisch); keine Info-Chatzeilen (Diana-[Share] entfernt).
  - Bewusst offen: Daten pro SkyBlock-Profil trennen (PageStore, Sacks, Museum, Accessory Bag), PageStore-Kodierung im Hintergrund,
    Karten neben Menüs (Produktentscheidung), Chat-Optimierung über `trimmedMessages` (braucht Mixin-Accessor).
- 1.56.30–1.56.31 (lokal, Wünsche vom 28.11.):
  - `fishing/RareCatchFx` ist der Auftritt **mythischer** Fänge (Jawbus, Thunder …). Er ist kein Moment, hat den eigenen Schalter
    `fishingCinematic` („Big entrance for mythic catches“) und braucht `fishingAlerts`. Minimal: Buchstaben, Farbe und ein Licht; Full
    zusätzlich Ränder, Ringe und Glow. Alle anderen seltenen Fänge bekommen `Alerts.rareTitle`. Die Cap-Warnung pulsiert nur noch bei
    Full und ohne zweite Schrift.
  - `combat/WhipBeam` neu:
    - Die Partikel werden in Scheiben von 0,3 Blöcken entlang des Hiebs gesammelt. Mitte und Streuung einer Scheibe ergeben die Breite
      des Bands.
    - Zwischen den Scheiben glättet Catmull-Rom. Gezeichnet wird ein Band aus `Gizmos.rect`, zur Kamera gedreht und fest in der Welt.
      Debug-Filled hat keinen Cull und schreibt keine Tiefe.
    - Jede Scheibe lebt 700 ms und blendet in den letzten 300 ms aus.
  - `HudBars`:
    - Charges als Zeichenreihe (`pips`: ≥ 3 gleiche Symbole, grau = verbraucht, Farbe der leuchtenden übernommen).
    - Vitality auch an „♨“ und „ⓥ“ erkannt.
    - Die Karte sitzt rechts der Hotbar, mit neuer HUD-Id `sidecard`.
  - **Ungeprüft:** die echten Zeichen der Charges und der Vitality, die Lebensdauer der Peitschen-Partikel und ob Hypixel sie mit
    Streuung (count > 0) oder einzeln schickt.
- 1.56.32: Vitality wird erkannt, auch wenn ihr Zeichen dem Overflow-Mana-Zeichen gleicht (`HudBars.kindOf`: rote Paare mit einem
  Zeichen ohne Herz = Vitality). Charges als Mulden mit gläserner Füllung und Animation (`HudBars.drawPips`).
- 1.57.0 **Paket 0** aus `docs/AUDIT.md`, behoben:
  - F1–F3: `data/ItemValue.unit(id)` ist die eine Stelle für „was ist es dir wert“ (Ironman = NPC). Genutzt von
    `garden/Visitors.price`, `mining/CorpseProfit` (Schlüssel), `data/Museum`; `combat/Alerts.worth` auf Ironman NPC. Museum auf
    Ironman: Liste „deine zuerst, dann meiste XP“, Klick = `RecipePanel.open`.
  - F4: `SlayerCalc.Type.motes()`.
  - F5: `FishingChat` – FIRST über `Trophies.sinceNew`.
  - F6: `events/Diana` – „Shared spot“, statt jede Party-Koordinate als INQUISITOR zu melden.
  - F7: `board/BestiaryWatch` (Kills einer Familie aus dem Tab-Widget), genutzt für Zealots.
  - F8: Prestige-Daten und -Zeile entfernt, Kuudra-Warps raus.
  - F9 (Teil): Goblin-Titel über `LuckShow.alert`.
  - F11: `Island.fishing()` mit GALATEA, HOLLOWS.
  - F12: Sky Mall ohne `boardHotm`.
  - Effekte aus dem Tab-Widget (`Effects.readTab`). `TabInfo`: eine Spielerzeile „[441] Name“ beendet ein fremdes Widget.
  - Offen: F10 (Rift-Ender-Chest, braucht Dump), Rest von F9 (in den Wellen).
- 1.57.1 **Welle 1 Mining** (aus `docs/AUDIT.md`):
  - Leichen je Art auf der Profit-Karte (`CorpseProfit`).
  - Chatzeile mit Wert für Leichen und das Nucleus-Bundle (`ChatBlocks`).
  - Restzeit des Mineshaft-Portals (`ShaftPortal`).
  - Board-Zeile „Worms“ (`WormTracker`, `BoardModules`).
  - Titel FORGE READY (`MiningFx`), HotM-Stufe grün (`HotmCalc`, `SlotText`).
  - Commission-Mobs leuchten (`mining/CommissionMobs`).
  - Kälte-Schwelle `coldWarnAt` (`ColdMeter`).
  - Pity-Schätzung (`BoardTracker`).
  - Taste „Aus dem Sack“ `@gfs` (`inventory/SackFetch`, nur in Menüs).
  - Commission-Weg in Dwarven Mines und Crystal Hollows (`CommissionGuide`, `IslandGraph`).
  - Weggelassen, weil die Texte nicht sicher bekannt sind: Excavation-Zeile, Fossil Muncher.
  - Ungeprüft: Rahmen der Leichen- und Nucleus-Blöcke, Tab-Formate (Pity, Forges), Commission-Namen und Gebietsgrenzen (geschätzt).
- 1.57.2 **Welle 1 Fishing** (aus `docs/AUDIT.md`):
  - Board-Zeilen aus `SeaCreatures.tick` (Nearby, Leben seltener SC, Totem, Golden Fish, Festival, Spirit Mask, Last kill), Schalter
    `fishingBoardRows`. Der Fishing-Teil bleibt 5 min nach einem Fang stehen. In den Hollows ersetzt die Wurm-Zeile „Nearby“.
  - `fishing/BobberTimer` (Welt-Label am eigenen Köder, grün ab 20 s in Lava), `fishing/FishingFestival` (Haie, Board-Zeile).
  - `FishingChat`: doppelte Bronze/Silber-Trophies aus (`fishingTrophyHide`), Zähler je Kreatur (`fishingSinceEach`, in fishing.json),
    Fangbedingung im Hover für 7 Fische.
  - Drop je Kreatur für 4 sichere Paare (Vial→Jawbus, Baby Yeti→Yeti, Megalodon→Great White Shark, Titanoboa Shed→Titanoboa).
  - Totem-Titel 30 s vorher (`fishingTotemWarn`). Spirit-Mask-Cooldown aus der Lore der getragenen Maske.
  - **Netz:** `Mayor.hasPerk` ruft die Wahl auf Hypixel auch ab, wenn die Mayor-Zeile aus ist (gleicher Endpoint, 20 min Cache) –
    gehört in die Netzwerk-Liste.
  - Weggelassen (nicht sicher bekannt): übrige Drop-Paare, Bedingungen von 10 Trophy-Fischen, Menüpfad der Hypixel-Einstellungen.
  - Ungeprüft: Totem-Tag „Remaining:“, Lore „Cooldown: Xs“, Drop-Zeilen (PET DROP), Perk-Name und Festival-Regel (Tag 1–3 je Monat),
    `isInLava()` am Köder, Breite der Board-Zeilen.
- 1.57.3:
  - `gui/HudBars`: einzelne Karten neben der Hotbar (HUD-Ids `vitality`, `charges`, `fuel` rechts; `arrows`, `bait` links), sie
    rutschen nach unten nach. Charges als Kreise in der Akzentfarbe. Fuel aus der Lore „Fuel: a/b“ des gehaltenen Drills. Pfeile und
    Köder aus dem letzten Hotbar-Slot (ungeprüft, vor allem der Köder). Defense-Leiste entfernt. Goldene HP (Absorption) = Leben.
  - `data/Icons.packModel`: hat ein geladenes Pack das Modell `skyblock:<id>` (Catharsis-Layout `assets/skyblock/items/`), bekommt das
    Icon dieses Modell und die ID in `custom_data`. Bücher über `skyblock:enchantments/<name>`. Pets fehlen (Ordner unbekannt).
  - Nicht gebaut, wartet auf den Besitzer: Server-Pack blocken wie Detexturify (falsche Meldung an den Server, „Paket-Manipulation“),
    Hypixel+ laden (CC-BY-NC-ND, nicht mitlieferbar).
  - **Welle 1 Foraging:** `foraging/HuntingChat` (kurze Shard-Zeilen, Contest in einer Zeile), `foraging/HuntrapGuard`, Floor Drops
    außerhalb des Safaris (`SafariEsp`), Logs/h auf der Foraging-Karte, AIR-Titel ohne Angel, Phantome im Safari stumm.
  - Ungeprüft: Huntrap-Lore und Menütitel sind geraten (braucht Dump in `/huntingtoolkit`), Form der Floor Drops auf Galatea,
    Contest-Zeilenfolge, Shard-Muster, Enchanted Log = 160.
- 1.57.4–1.57.6: HP = erstes „a/b“ der Action Bar (`HudBars.parse`); Charges als feste Reihe (`pipCap`, Hypixel schreibt nur die
  übrigen); Pfeil/Köder ohne Karte.
- W3-Rohdaten (Ok des Besitzers 28.11.): 27 MIT-Dateien aus SkyHanni-REPO und NEU-REPO liegen in `tools/data/raw/` (in `.gitignore`,
  mit beiden Lizenztexten). Daraus werden Tabellen gebaut, die Rohdateien kommen nicht in die Jar.
- 1.57.7 **Welle 1 Allgemein:**
  - Neu: `data/UpdateCheck` (**Netz:** GitHub-Releases-API, einmal je Start, `updateCheck` an – in die Netzwerk-Liste),
    `world/Clean` (ferne Entities, leere Rüstungsständer, Pet-Schilder, Blitze, Partikel je Art, ruhige Hand – alle aus),
    `chat/PlayerLine`, `inventory/XpLine`, `inventory/CursorKeep`, `gui/TipScroll`.
  - Neue Mixins: `ParticleEngineMixin`, `ItemInHandRendererMixin`, `DefaultTooltipPositionerMixin`, `MouseHandlerAccessor`.
  - Erweitert: Amboss-Marken und Buch-Kürzel (`SlotMarks`, `SlotText`), „wo liegt es“ und „Can make“ (`planner/Stock`,
    `RecipeView`, `ItemBrowserScreen`), Chat-Filter, God-Potion-Titel (`board/Effects`).
  - Ungeprüft: alle Chat-Texte der neuen Filter, Spieler-Zeilen-Formate, Lore „N Exp Levels“, Pet-Schild-Format, Partikel-Namen,
    Tooltip-Scroll mit Glas-Tooltips, Maus zurücksetzen.
- 1.57.8 **Welle 1 Farming:** Bestand am „Accept Offer“ und Sperre von „Refuse Offer“ bei seltener Belohnung (`garden/Visitors`,
  `SlotMarks`), Taste `@pestPlot` (ein `/plottp`, `nav/GardenPests`), `garden/PestProfit`, Coins/h und Maus-Sperre `@mouseLock`
  (`garden/FarmingHud`, neues Inject `Entity.turn` in `EntityMixin` – sperrt nur die eigene Maus), zwei Chat-Filter.
  - Ungeprüft: Knopf „Refuse Offer“, Liste seltener Belohnungen (aus dem Gedächtnis), `/plottp <n>`, Tool-ID → Crop-ID, Kill-Zeile der
    Pests, Besucher-Dialog-Format. Weggelassen: Kontest-, Angebots- und Pest-Spawn-Zeilen (brauchen Chat-Mitschnitt).
- 1.57.9: About > „Turn everything off“ und Seite „Debug“ (`Catalog.part/allOff/allBack`, ein Schalter je Seite über `setArea`).
- 1.57.10 **Fix-Runde 1.56.29 zurückgenommen** (Wunsch des Besitzers 28.11.: sie hat vieles kaputt gemacht, u. a. Scatha-Anzeige und
  Mob-ESP):
  - Kein Stand von vorher vorhanden; die Edits der Runde wurden aus den Sitzungsprotokollen gelesen und rückwärts angewendet
    (`scratchpad/fixround-edits.json`, `reverse-edits.ps1`). 516 von 608 Edits sind zurück, 25 mussten wieder rein (spätere Features
    brauchen sie; `gui/HudBars` ganz), 39 waren später überschrieben, 18 ganz neu geschriebene Dateien bleiben Runden-Stand.
  - Sicherung des Stands davor: `skyglass-src-backup-1.57.9-before-undo.zip` auf dem Desktop.
  - Damit wieder weg: try/catch um Chat-Handler (`ChatComponentMixin`, `Alerts`), sicheres Schreiben der Config, Board-Fixes,
    Pathfinder-Zaun-Fix, „ein Klick = ein Menüklick“ bei Sets. **Die Changelog-Abschnitte ab 1.56.29 beschreiben teils Fixes, die nicht
    mehr drin sind.**
  - Nächster Schritt: Debug-Mitschnitt (`/sg debug start`), der Besitzer spielt 2 h, danach Auswertung und gezielte Fixes.
- Board-Dump vom 28.11. (Hypixel, Dwarven Mines, `config/skyglass/dumps/scoreboard-20261128-075624.txt`):
  - Die Effekte stehen als Tab-Widget „Active Effects: (36)“ mit „Cookie Buff: 4M“ – `board/Effects` liest bisher nur den Footer.
  - Die zweite Spielerspalte (Zeilen mit §-Codes) landet in `TabInfo` im letzten Widget („active effects“).
  - Namen im Tab tragen Zeichen aus dem privaten Bereich (``, ``) zwischen den Buchstaben.
  - Sidebar-Zeilen haben eingestreute Codes mitten im Wort („Dwarven V§s§billage“), der Parser kommt damit klar.
- Alle Versionen und was sie enthalten: `CHANGELOG.md` (neueste oben; bis 29.11.2026 stand das in der `README.md`). Feature-Abgleich mit Skyblocker/SkyHanni:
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

### 3. Als Nächstes: Plan bis 2.0 (docs/REDESIGN.md §8, Stand 28.11.)
- Regeln für jedes neue Feature in §8.1: an Ort und Stelle, eine Klasse, gecacht, eine Katalog-Zeile, per Dump belegt, Ironman-tauglich.
- Reihenfolge: **1.56.30 Prüfen** (Dump-Runde des Besitzers, Liste in §8.4) → 1.57 Insel → 1.58 Scoreboard + Tab (mit Garden-ETA)
  → 1.59 Kern (Context, Performance, ESP-Hauptschalter, Daten je Profil, Update-Hinweis) → 1.60 Menü-Daten → 1.61 Item- und Chat-Daten
  → 1.62 Menü-Karten an Ort und Stelle → Freeze 17.12. → `v2.0.0-rc.1` 20.12. → 2.0.0 am 26.12.
- **Versionsnummer 1.59.24 (Besitzer, 28.11.2026):** Der Stand von 1.57.19 heißt jetzt 1.59.24, ohne inhaltliche Änderung. Ab hier
  wird weitergezählt (1.59.25 …). Die Nummern in `REDESIGN.md` §8 (1.58 Scoreboard, 1.59 Kern, 1.60 …) sind nur noch Namen der
  Schritte, keine Versionsnummern: Scoreboard + Tab und Kern sind noch nicht gebaut.
- **Next (nach 2.0, noch nicht released; „Ja, einbauen“ des Besitzers am 29.11.2026): Aetherion kommt per Download.**
  - Der Besitzer hat bestätigt, dass er alle Teile des Pakets weitergeben darf. Das Paket liegt als eigenes GitHub-Release
    `aetherion-0.3.1` im SkyGlass-Repo (`Aetherion-0.3.1.zip` + `.sha256`), **nie als „latest“** (`--latest=false`): Updater und
    Webseite lesen `releases/latest` und müssen dort die Mod finden. Ein Tag ohne `v` löst keinen Build aus.
  - `tools/aetherion_pack.py <AETHERION.zip> <Ordner>` baut den Download: nur Pack-Dateien (PNG, JSON, mcmeta, properties, Schrift,
    Texte in `texts/`); alles andere bleibt draußen und wird gelistet (bei 0.3.1: eine vergessene Notiz-Datei und `desktop.ini`),
    Text, der privat aussieht, bricht ab. Reihenfolge, Ordner-Einträge und Daten bleiben wie im Original. Es druckt `VERSION`,
    `SIZE`, `SHA256` für `packs/Aetherion` und den `gh release create`-Befehl (Ablauf in `docs/WORKFLOW.md`).
  - `packs/Aetherion`: „Use Aetherion“ an und kein Paket da → `data/Download.fetch` (reines Java, eigener Thread, über `.part`, nur
    genau diese Größe und dieser SHA-256) in den resourcepacks-Ordner, dann `repo.reload()` und einschalten. Von Hand abgelegte
    Pakete (Name enthält „aetherion“) werden benutzt, wie sie sind. Wer einen älteren SkyGlass-Download hat (`Aetherion-<zahl>.zip`),
    bekommt den Knopf „Update Aetherion“; die alte Datei geht 20 s nach dem Wechsel, wenn sie nicht mehr benutzt wird. Fehlt
    Catharsis oder ETF, öffnet ein Knopf die Modrinth-Seite.
  - **Geprüft:** der Download außerhalb des Spiels gegen die echte Adresse (Größe, SHA-256, falsche Datei und 404 abgelehnt, nichts
    bleibt liegen). **Ungeprüft:** alles im Spiel (Schalter, Fortschritt, Einschalten nach dem Download, Update-Knopf).
  - **Beim 2.1-Release mitnehmen:** Webseite (`site/index.html`): Aetherion in die Feature-Liste, und die Antwort auf „Does it send
    anything about me?“ um den Paket-Download ergänzen.
- **README neu (29.11.2026, Wunsch des Besitzers: übersichtlicher, mehr Design, Features als Karten mit Bildern, Banner mit
  Links):** Die `README.md` ist nur noch die Startseite. Die 140 Versionsabschnitte und `## Next` stehen in `CHANGELOG.md`
  (neueste oben; `build.yml` schneidet die Release-Notes jetzt dort heraus, lokal gegen 2.0 und 1.59.39 geprüft – gleicher Text
  wie vorher), die alten Anleitungs-Abschnitte in `docs/GUIDE.md`. Bilder: `docs/readme/` aus `tools/readme/art.html` mit
  `tools/site/render.mjs` (neu: Chrome über das DevTools-Protokoll, schreibt WebP); Ablauf in `docs/WORKFLOW.md`. Prompts für
  eigene Hintergründe: `docs/brand/README-PROMPTS.md`. Slayer, Planner, Chat und Updates haben noch keine Karte (kein Bild) und
  stehen unter „Also inside“.
- **Webseite (29.11.2026, Wunsch des Besitzers):** `site/` (reines HTML/CSS/JS, kein Build) geht über `.github/workflows/pages.yml`
  nach GitHub Pages: https://noxtryn.github.io/SkyGlass/. Der Download-Knopf holt Version und Jar-Link der neuesten Release von der
  GitHub-API. Das Teilen-Bild `site/assets/og.png` wird aus `tools/site/og.html` gerendert (Befehl steht in der Datei). Lokal
  ansehen: `python -m http.server 4173 --directory site`. Eine Änderung nur an `site/` ist kein Release der Mod.
  - **Bilder (29.11.2026, vom Besitzer mit ChatGPT erzeugt):** acht WebP in `site/assets/media/` (hero, mines, hollows, fishing,
    forest, garden, desert, glass), fest in `index.html` (Hero, Abschnitt „Islands“, Abschluss). Der Pixel-Himmel aus Code und
    `manifest.json` sind weg. Drei fotorealistische Bilder passten nicht zum Würfel-Stil und sind nicht drin.
  - **Neu gebaut am 4.12.2026 für 5.0 (lokal, nicht gepusht):** `index.html`, `styles.css`, `app.js` komplett neu – Hero mit HUD-Karten
    über `hero.webp`, Kacheln mit den Spiel-Icons (`site/assets/icons/`, aus `tools/pack/build.mjs`), Insel-Leiste, SkyGlass Icons
    (`assets/icon-wall.png`), KI, zwei Ausgaben, „New in 5“, Install, FAQ. **„Living pictures“/`SCENES` gibt es nicht mehr** (der
    Absatz darunter beschreibt die alte Seite); Bewegung ist nur noch das langsame Gleiten des Hero-Bilds und das Einblenden.
    Echte Screenshots: als `site/assets/shots/{hud,storage,auction,bazaar,settings,diana}.webp` ablegen – Rahmen ohne Datei nimmt
    `app.js` heraus. Store-Links: `STORES` in `app.js` füllen, dann werden die Knöpfe „Modrinth“/„CurseForge“ aktiv.
  - **(alte Seite) „Living pictures“:** jedes Bild ist ein `.live` mit `.live-move` (Bild + `.live-fx`). `app.js`, `SCENES`: je Bild das langsame
    Gleiten und die Lichter (Laterne flackert, Kristall atmet), Funken, Nebel, Wasserfall – alle Stellen in Prozent des Bildes, am
    Bild vermessen. Die Lichter werden erst gebaut, wenn das Bild geladen und nah am Bildschirm ist; außerhalb pausiert alles.
    Das Bild behält seine Form (`--ar`) und deckt seinen Rahmen (`--px`/`--py` = was beim Beschneiden sichtbar bleibt), deshalb
    sitzen die Lichter in jedem Rahmen richtig. Neues Bild = neue Zahlen in `SCENES`.
  - **Weniger Bewegung (`html.calm`):** wenn das System es verlangt (`prefers-reduced-motion`) oder der Besucher den runden Knopf im
    Hero drückt (in `localStorage` „motion“ gemerkt; `index.html` setzt die Klasse vor dem ersten Bild). Dann gleitet, fliegt und
    poppt nichts; Lichter und Sterne leben weiter. **Auf dem PC des Besitzers sind die Windows-Animationen aus** – jeder Browser dort
    meldet „weniger Bewegung“, auch Chrome im Hintergrund: für Prüf-Bilder `--force-prefers-no-reduced-motion` setzen.
  - Video-Prompts für ChatGPT und der Stand je Bild: `docs/brand/WEBSITE-PROMPTS.md`. Ein Video (`hero.mp4` …) ersetzt später das
    `<img>` in seinem `.live-move`; die Lichter aus `SCENES` fallen für dieses Bild dann weg.
- **2.0 (29.11.2026, Wunsch des Besitzers, released):** Ab hier zählen die Versionen 2.0, 2.1, 2.2 … und nur auf sein Wort
  (CLAUDE.md „Versionen seit 2.0“).
  - **Soft-Cheats gesperrt** (`world/Soft`, `softCheats` in der Config, Standard aus): nichts leuchtet, keine ESP-Zeichnung, die
    Einstellungen dazu sind versteckt (`Opt.soft()`, 51 Einstellungen im Katalog). Entsperren und wieder sperren: 15 Klicks in 2 s auf
    die SkyGlass-Karte der Einstellungen (`SettingsScreen.tap`). Durchgesetzt an zwei Stellen: Leuchten (`mixin/MinecraftMixin`,
    `mixin/EntityMixin`, Liste in `world/Glows`) und die ESP-Zeichnungen je Frame (`mixin/LevelRendererMixin`, ESP-Block); dazu
    schalten OreEsp, MineshaftEsp, PowderChests, FrozenTreasure, HollowsStructures und GlowingMushrooms gesperrt ihr Suchen ab.
  - **Streamer-Modus** (`streamerMode`): Leuchten nur mit freier Sicht (`Soft.sees`, je Entity alle 4 Ticks), ESP-Zeichnungen ohne
    „always on top“ (`mixin/GizmoInstanceMixin`).
  - **Mod Menu:** `ModMenuEntry` (Eintrag „modmenu“ in fabric.mod.json, API nur zum Kompilieren in `libs/`).
  - **Aetherion** (`packs/Aetherion`, eigene Seite): schaltet das Paket aus dem resourcepacks-Ordner an und aus, zeigt Catharsis / ETF.
    **Das Paket ist nicht in der Jar** (38 MB, eigene Datei im resourcepacks-Ordner); seit „Next“ lädt SkyGlass es selbst (oben).
  - Behoben: Trevors Tier leuchtete in 1.59.39 nicht (die zweite Liste in `MinecraftMixin` kannte `PeltGuide` nicht).
  - **Ungeprüft auf Hypixel:** alles; der Streamer-Modus und die Sperre sind nie im Spiel gelaufen.
- **1.59.36–1.59.39 (29.11.2026, Wünsche des Besitzers; mit 1.59.39 released):**
  - 1.59.36 `mining/ShaftType`: Titel beim Betreten eines Mineshafts aus dem Scoreboard-Code (`JADE_1`, `RUBY_C`, `FAIR_1`; Wiki).
    `mining/HotmCalc`: Heart of the Forest wie HotM (Tooltip-Kosten, grüne Stufenzahl, Summe). Preise = Wiki-Formeln in `FOREST`; ein
    Perk bekommt nur Zeilen, wenn die Formel den Preis trifft, den das Menü selbst zeigt.
  - 1.59.37 Board-Zeile HotF (`BoardModules.hotf`, Schalter `boardHotf`). Beide Bäume lesen Stufe und XP von den „Tier N“-Items
    (`board/HotmCalc.fromTiers`, echte Lore aus einem Log: „Progress: 48.9%“, „195,598/400k“); HotF zählt mit der Board-Zeile „HOTF:“ weiter.
  - 1.59.38 `data/UpdateCheck` + `update/Swap`: Auto-Updater. Fragt jede Minute `releases/latest` (Redirect, kein API-Limit), lädt Jar
    und `.sha256` aus dem Release, prüft beides, Titel „PLEASE RESTART“ alle 30 min, tauscht die Jar beim Schließen (eigener Java-
    Prozess, nie zwei Jars). **Jedes Release braucht die `.sha256` (macht `build.yml`).** Builds mit `src/private` und der Dev-Client
    werden nie ersetzt.
  - 1.59.39 Seite **Mushroom Desert**: `desert/GlowingMushrooms` (Pilze mit Partikeln in der Glowing Mushroom Cave über `BlockGlow`),
    `desert/PeltGuide` (Trevor: Weg über `IslandGraph.goPoint` und `farming_graph.json.gz`, Tier-Glow, Rückweg). Keys-Seite: eigene Tasten
    und Kurzbefehle als Zeilen (`settings/ShortcutScreen`), Start-Kurzbefehle `/h`, `/d` (`rev` 15).
  - **Ungeprüft auf Hypixel:** alles davon. Besonders: Form des Mineshaft-Codes, Preis- und Whisper-Zeilen im HotF-Menü, ob „HOTF:“
    mit der EXP wächst, welche Partikel die Glowing Mushrooms schicken (jede Art zählt, zweimal im Abstand), Trevors Zeilen ohne
    Farben und das Namensschild seines Tiers (Rarity-Wort + ❤ oder Tierart).
- **1.59.28:** (a) `nav/Pathfinder` kann springen (`jumps`: Lücken bis 3 eben, 2 bei +1, 4 abwärts, beliebige Richtung, nur von
  Kanten aus; `LEAPS`, `leap`, `flight`) und klettern (`CLIMB`, Leitern und Ranken). Sprünge nur für Ziele mit `Navigator.jumps(t)`
  (bisher nur Heavy Pearls). (b) **Hypixel Mod API** als optionale Anbindung (Wunsch des Besitzers): `libs/mod-api-1.0.2.jar` (MIT,
  nur `compileOnly`, Lizenz daneben), `board/ModApi` + `board/ModApiBridge` (nur die Bridge nennt API-Klassen, geladen wenn die Mod
  `hypixel-mod-api` da ist, Anmeldung bei `CLIENT_STARTED`), Location-Paket → `BoardReader.island()` nimmt es als Rückfall, wenn Tab
  und Board nichts sagen; `/sg status` zeigt es. Die API liefert nur Ort, Party, Rang, Ping – **keine Profil-Daten**. (c) Heavy
  Pearls: auch bei Ortszeile „Matriarch's Lair“, Rein/Raus an einem Sprung der Position erkannt. Alles ungeprüft auf Hypixel.
- **1.59.27:** `events/HeavyPearls` (Wunsch des Besitzers): im Belly of the Beast der kürzeste Rundweg über alle Heavy Pearls und
  zum Ausgang, zu Fuß (`Navigator.walk` erzwingt die Geh-Regeln), Linien und Nummern für den Rest der Runde. Ausgang wird gelernt
  (`cfg.pearlExit`, beim Verlassen in die Matriarch's Lair) oder mit `/sg pearl exit` gesetzt. **Alles ungeprüft:** woran eine Perle
  erkannt wird (Name „Heavy Pearl“ an Namensschild, Item oder Armor Stand), die Grenze von drei am Tag, der Ortsname. Bei Fehlern
  `/sg dump nearby` im Belly.
- **1.59.26:** Hypixels „Drill Fuel“ aus der Rest-Zeile über den Balken genommen, solange die Fuel-Karte an ist (`gui/HudBars.parse`).
- **1.59.25:** READY-Titel der Pickaxe-Fähigkeit ganz entfernt (`gui/Titles`, Ring in `MiningFx`, „ready“-Pop in
  `combat/Cooldowns` für Drill / Pickaxe / Gauntlet), Wunsch des Besitzers. Pfadfinder: ein Block-Ziel muss vom Pfad-Ende aus sichtbar
  sein (`nav/Sight`, `Navigator.sight`, `Pathfinder` mit `see`), `MAX_NODES` 120 000, `Navigator.failed`. `CommissionGuide`: Ankunft nur
  mit Sicht oder Material unter dem Fadenkreuz, Tabelle `GATES` mit bekannten Eingängen (Peridot in den Glacite Tunnels: 92 122 398;
  der Pfad endete vorher an der Wand bei 115 127 379). Ungeprüft auf Hypixel.
- **Stand 28.11. abends, Version 1.59.24 (vorher 1.57.19; lokal, nicht committet; letzter Release v1.56.9):** Die Nummern 1.56.30 bis 1.57.18 sind
  für Wünsche des Besitzers verbraucht worden (Fishing, Vergleichsrunde, Slayer), nicht für die Planschritte. Der Plan
  gilt in der Reihenfolge weiter, die Nummern verschieben sich.
  - 1.57.9–1.57.11 Debug: Seite für Tester, `/sg debug start|stop|mark` (`debug/DebugLog`, `DebugProbe`) schreibt Chat, Board, Tab,
    Menüs und Welt nach `config/skyglass/debug`. Fehler zuerst damit belegen.
  - 1.57.12–1.57.18 Slayer: Boss- und Miniboss-Titel aus den Chatzeilen („SLAYER BOSS! The … spawned!“), Quest aus dem Tab-Widget
    „Slayer:“ (`BoardReader.fromTab`; die Level-XP-Zeile ist kein Fortschritt), Karte nur mit Quest. `combat/SlayerGoal`: Ziel-Item je
    Slayer (`cfg.slayerGoals`, Menü auf Combat & Slayer, `/sg goal`), Schritte aus dem Rezept, Bosse und Quest-Kosten bis zum Ziel,
    `LuckShow.goal` beim Ziel-Drop (Ausnahme zu „keine Moments“, Wunsch des Besitzers). Ungeprüft: Drop-Tabelle je Boss in
    `SlayerGoal.tableDrop` (aus dem Gedächtnis), Tab-Widget ohne Quest, Chatzeile des Capacitor-Drops.
  - 1.57.19 aus dem Schritt „Prüfen“: `/sg status` (`debug/Status`) und Strg+Shift+D im eigenen Inventar (`Dump.current`). Offen aus
    „Prüfen“: die Dump-Runde des Besitzers (§8.4) und „wann passte welches Muster zuletzt“ in `/sg status`.
  - Offene Fehler ohne Beleg: Mob-ESP und Scatha-Anzeige (längerer Mitschnitt in den Crystal Hollows nötig), „SLAIN + Zeit“ ist mit
    archivierten Moments unsichtbar (Frage an den Besitzer offen).
  - `src/private`: Teile des Besitzers, die nicht öffentlich sind (in `.gitignore`; nie committen, nie löschen, nie `git clean -x` -
    es ist die einzige Kopie). `build.gradle` baut den Ordner mit, wenn er da ist; GitHub hat ihn nicht, also sind Jar und Releases
    ohne. Der öffentliche Code spricht nur über `dev.skyglass.Addons` mit ihm. Die CI bricht ab, wenn er im Repo oder ein Teil davon
    im Jar ist.
- Offene Fragen an den Besitzer: §8.6. Nach 2.0 oder gestrichen: §8.5 (Dungeons, Spotlight, Rollen, Carnival, Diana-Burrows …).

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
