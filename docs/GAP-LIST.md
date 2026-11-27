# Gap-Liste: was SkyHanni und Skyblocker haben, SkyGlass noch nicht

> **Kurswechsel (27.11., 1.56.7):** Der Besitzer will vorerst **keine Dungeon-Features** und **keine neuen HUD-Karten**. Gefragt sind Daten-Features an Ort und Stelle (Tooltip-Zeilen, Zahlen auf Slots, vorhandene Board-Zeilen) wie in SkyHanni/Skyblocker. Die Dungeon-Punkte dieser Liste (#19-#26) ruhen; diese Liste gilt als zu oberflächlich und wird durch eine genaue Daten-Feature-Liste ersetzt.
> **Erledigt (1.56.6):** Spirit-Leap-Overlay (#20).
> **Erledigt (1.56.5):** Terminal-Solver (4 von 6, Teil von #26), Three Weirdos (Teil von #25).
> **Erledigt (1.56.4):** Fairy Souls aus dem NEU-REPO (#17), `/gfs`-Vervollständigung (Teil von #14), Item-Lock gegen NPC-Verkauf/Salvage/Trade (#3).

Stand 27.11.2026, SkyGlass **1.56.3**. Quellen (nur Feature-Namen und -Beschreibungen gelesen, **kein Code** – beide Mods LGPL):
SkyHanni `docs/FEATURES.md` (Branch beta), Skyblocker `README.md` + `lang/en_us.json` (`skyblocker.config.*`, Branch master).
SkyGlass-Stand aus `README.md`, `docs/HANDOFF.md`, `docs/FEATURES-MAP.md` und `settings/Catalog` (dort steht jede Funktion genau einmal).

**Legende**
- **SH** = SkyHanni, **SB** = Skyblocker, **Recherche** = aus `docs/REDESIGN.md` §7 (beliebt, aber in keiner der beiden Listen).
- **SkyGlass:** *fehlt* oder *teilweise* (was schon da ist: Hinweis-Spalte oder „Vorhanden“-Zeile des Bereichs).
- **Aufwand:** **S** = kleiner Baustein (Stunden bis 1 Tag), **M** = eigene Funktion (ein paar Tage), **L** = große Baustelle (eine Version).
- **Hinweis:** *Menü-Dump* = Menü-/Lore-/Chat-Texte erst vom echten Server holen (Strg+Shift+D, `/sg board dump`, `/sg dump nearby`);
  *Daten: …* = nur aus MIT-Repos (NEU-REPO, SkyHanni-REPO, SkyblockRepo) mit Lizenztext, Download nur mit Ok des Besitzers;
  *Spielfakten* = Orte/Antworten aus dem Community-Wiki oder selbst gemessen; *Dienst → nein* = bräuchte einen fremden Server
  (Crowd-Daten, API-Key) – passt nicht zu „SkyGlass sendet nichts“; *Makro / Automatik / Paket-Trick → nie*;
  *Ironman: egal* = nur Bazaar/AH; *Besitzer fragen* = früher bewusst weggelassen.

## Grundlagen zuerst (Top 40)

Was die meisten Spieler jeden Tag benutzen und SkyGlass noch fehlt – in dieser Reihenfolge bauen.

| # | Feature | Warum | Aufwand |
|---|---|---|---|
| 1 | Trank-/Effekt-Timer (God Potion, aktive Effekte, Warnung vor Ablauf) | Fast jeder hat God Pot/Effekte; SkyGlass zeigt heute keinen | S–M |
| 2 | Update-Hinweis bei neuem GitHub-Release | Nur GitHub-Verteilung: ohne Hinweis bleiben Spieler auf alten Jars | S |
| 3 | Item-Schutz komplett: gesperrte Items nicht an NPC verkaufen, salvagen, traden | Item-Lock schützt heute nur vor dem Wegwerfen; NPC-Verkauf ist der häufigste Unfall | S |
| 4 | Boss-Leben groß für alle Bosse (Damage-Indicator: Leben, DPS, Zeit bis Kill) | Kampf überall; heute nur Slayer-Boss und seltene Seekreaturen | M |
| 5 | Quiver-Warnung (wenig Pfeile, nach dem Dungeon) | Die Pfeilzahl wird schon gelesen, aber nie gewarnt | S |
| 6 | Mehr Zahlen auf Items: Potion-Level, Dungeon-Qualität/Floor, Bestiary, Crop-Milestone, Essence, Attribut, Sterne, Kuchen-Jahr | Jedes Menü auf einen Blick; `gui/SlotText` gibt es schon | S |
| 7 | Lange Tooltips scrollen + römische Zahlen als Zahl | Pet-/Accessory-Lore läuft aus dem Bild; „XXIV“ liest keiner gern | S |
| 8 | „Was kann ich jetzt craften?“ + Craft-Kosten im Tooltip | Ironman-Kern; Rezepte und Bestand (`planner/Stock`) sind schon da | S |
| 9 | Essence-Shop + Sterne „bis Max“ mit Bestand | Tägliche Upgrade-Frage; NEU-Daten (`essenceshops`) liegen im Zip | S |
| 10 | Bestiary-Menü: Kills bis zur nächsten Stufe / bis Max | Bestiary bringt Magic Find und SB-XP; heute gar nichts | S |
| 11 | Eigene Chat-Regeln (Regex → ausblenden, ersetzen, Titel, Ton) | Skyblocker-Klassiker; ersetzt viele Einzel-Filter | M |
| 12 | Spieler-Chat aufräumen (Level-/Rang-Klammern, Level-Farbe, Ironman-/Bingo-Zeichen) | Betrifft jede Chatzeile anderer Spieler | S |
| 13 | Mehr Spam-Filter (Dungeon-/Boss-Dialoge, fremde Tode, Trank-Zeilen kompakt, Fire Sale, Winter-Geschenke, Sack-Zeilen) | Weniger Lärm im Chat | S |
| 14 | Tab-Vervollständigung für `/gfs` (Sack-Items), `/show`, `/pv`, RNG-Meter | Ironman holt alles aus den Sacks; die Sack-Namen kennt SkyGlass | S |
| 15 | Chat-Suche + Zeitstempel beim Hovern | „Was stand da vorhin?“ – der Glas-Chat hat die Zeilen schon | S–M |
| 16 | Party-Helfer: Mitglieder hervorheben + Klickleiste (Transfer, Warp, Kick, Allinvite) | Dungeons, Kuudra, Diana laufen in der Party | S |
| 17 | Fairy Souls: alle Orte + Pfad zur nächsten fehlenden | Heute nur Köpfe in geladenen Chunks | S |
| 18 | Routen auf allen Inseln → `/sg area <NPC/Ort>` überall | Heute nur Minen + Galatea; Hub, Park, Crimson, End fehlen | M |
| 19 | Dungeon-Score (S/S+, Titel bei 270/300, Crypts, Deaths, Secrets) | Die wichtigste Zahl jedes Runs | M |
| 20 | Spirit-Leap-Overlay (Glas-Karten: Name, Klasse, Leben) | Jeder Run; passt genau zum Overlay-Stil | S–M |
| 21 | Party Finder: Cata-/Klassen-Level farbig, freie Klassen im Tooltip | Vor jedem Run | S |
| 22 | Croesus: ungeöffnete Truhen, Profit je Truhe, Kismet, Limit | Die Reward-Chest-Rechnung gibt es schon – nur das Menü fehlt | S |
| 23 | Dungeon-Kleinkram: Livid-Finder, Wither-/Blood-Tür, Mitspieler nach Klasse, Low-HP-Warnung, Secret-Ton | Je ein kleiner Baustein, in jedem Run gebraucht | S |
| 24 | Dungeon-Karte (Map-Item: Räume, Spieler, Haken) | In jedem Dungeon-Mod Standard | L |
| 25 | Puzzle-Solver (Weirdos, Trivia, Tic Tac Toe, Blaze, Creeper, Ice Fill, Silverfish, Boulder, Teleport Maze, Waterboard) | Grundausstattung für Dungeons; bisher bewusst weggelassen → Besitzer fragen | M–L |
| 26 | F7/M7: Terminal-/Device-Löser + Goldor-Wegpunkte | Endgame-Standard; der Terminal-Löser wurde in 1.27 entfernt → Besitzer fragen | M |
| 27 | Slayer-Reste: RNG-Meter-Menü, Drops am Boden benennen, unwichtige Mobs ausblenden, Maddox-Belohnungen, Effigies | Slayer ist fast komplett – das sind die Lücken | S |
| 28 | Diana: Burrows durch Wände + Richtung aus der Spaten-Spur + nächster Warp | Heute nur die Zähl-Karte; Kern jedes Diana-Jahrs | M |
| 29 | Garden: Crop-Milestone-Karte mit ETA + Rancher's-Boots-Speed-Presets | Täglich beim Farmen; für 2.0 schon geplant | S–M |
| 30 | Garden: Besucher-Einkaufsliste (alle Besucher, Sack-Bestand, seltene Belohnung, „Craftable!“) | Ironman bezahlt mit Bestand, nicht mit dem Bazaar | S–M |
| 31 | Garden: Jacob's Contest – Crops/FF je Medaille, Kontest-Statistik | Jede Stunde ein Kontest | M |
| 32 | Garden: Pest-Cooldown, Spray-Ablauf, Pest-Trap voll + Maus-Sperre | Farm-Alltag, lauter kleine Bausteine | S |
| 33 | Minions: Hopper-Coins/Tag, zuletzt geleert, craftbare Minions, „Minion voll“ | Ironman verdient auf der eigenen Insel | S |
| 34 | Kuudra: Supply-/Fuel-/Pearl-/Ballista-Wegpunkte, Kuudra-Glow + Leben, Danger-/Pfeilgift-Warnung | Steht seit Langem auf „next“ | M |
| 35 | Crimson Isle: Daily-Quest-/Reputation-Helfer, Miniboss-Respawn-Timer, Dojo-Hilfen | Tägliche Quests auf der Insel | M |
| 36 | Hoppity: Ei-Ortung (Egglocator-Spur) + fehlende Ei-Orte | Jedes Hoppity-Event; FEATURES-MAP „later“ | M |
| 37 | Rift: Enigma-Soul-Wegpunkte + Kleinhelfer (Larven, Odonata, Effigies, Ubik) | Der Rift-Fortschritt hängt an den Souls | M |
| 38 | Fishing-Reste: Thunder-Sparks, Köder-Anzeige/-Warnung, seltene SC teilen, Hotspot-Richtung | Dann ist Fishing komplett | S |
| 39 | Event-Helfer: Carnival, Jerry/Frozen Treasure, Spooky (Primal Fear), New-Year-Cakes | Jährliche Events; jeweils klein | S–M |
| 40 | FPS-Schalter: ferne Entities, nutzlose Rüstungsständer, Partikel, Rüstung anderer | „FPS zuerst“ – billig und beliebt | S |

## Allgemein / UI & Inventar

**Vorhanden:** Glas-HUD, Scoreboard (3 Stile), Tab-Liste, Leisten (HP/Mana/XP/Defense/Vitality/Skill-XP), HUD-Editor, FPS·Ping·TPS, Boss-Bars,
Pet-Kachel, Rarity überall, Theme-Tooltips, Storage-/Wardrobe-/Equipment-/Loadout-Overlays, Item-Lock (Wegwerfen), Cooldowns + „bereit“,
Schnellleiste, Wiki F4, Strg+F, Mausrad-Seiten, Fuel-Leiste, Amboss-Paare, Item-Liste + Rezepte R/U, Fullbright, sauberer Bildschirm,
Server-/Kick-/Cookie-Titel, Kalender in Ortszeit, Erinnerungen, Aliase + Befehlstasten, Teleport-Vorschau + Smooth TP, Pfade/Wegpunkte, Dashboard.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Trank-/Effekt-Timer, God-Pot-Ablauf | SH+SB | fehlt | S–M | Tab-Footer „Active Effects“ + `/effects`-Menü; Menü-Dump |
| Update-Hinweis neue Version | SH+SB | fehlt | S | öffentliche GitHub-Releases-API; im README unter „Network“ nennen |
| Boss-Leben groß, DPS, Zeit bis Kill | SH+SB | teilweise | M | Slayer-Boss-Karte + seltene SC da; Dungeon-, Kuudra-, Arachne-, Inquisitor-Bosse fehlen |
| Lebensbalken über Mobs | SB | fehlt | S–M | aus dem Namensschild, nur in `espRange` (FPS) |
| Quiver-Warnung (wenig Pfeile, nach dem Dungeon) | SH+SB | fehlt | S | Pfeilzahl liest `BoardTracker` schon |
| Leisten: Speed, Luft, Absorption | SB | teilweise | S | Luft nur als Fishing-Titel |
| Item-Schutz: NPC-Verkauf, Salvage, Trade, Bazaar-Verkauf | SH+SB | teilweise | S | Item-Lock blockt nur Wegwerfen; Klick blocken ist erlaubt |
| Mehr Slot-Zahlen (Potion, Dungeon-Qualität, Bestiary, Crop-Milestone, Essence, Attribut, Sterne, Kuchen-Jahr, SB-Level, Toolkit) | SH+SB | teilweise | S | `SlotText` hat Pets, Bücher, Minions, Skill/Collection, HotM/HotF |
| Tooltips scrollen | Recherche | fehlt | S | |
| Römische Zahlen → Zahlen | SH | fehlt | S | nur Anzeige, abschaltbar |
| Bestiary-Overlay (Kills bis Stufe/Max) | SH+SB | fehlt | S | Menü-Dump |
| SkyBlock-Guide / SB-XP-Aufgaben markieren | SH+SB | fehlt | S | Menü-Dump |
| Ausrüstung im normalen Inventar | SB | fehlt | S–M | Equipment ist aus dem Overlay bekannt |
| Pets-Menü: aktives Pet, Pet-Item-Symbol, Candy-Zahl | SH+SB | teilweise | S | Level-Zahl + Pet-XP da |
| Power Stones: fehlende/Favoriten im Maxwell-Menü | SH+SB | fehlt | S | Menü-Dump |
| Kompaktor-/Deletor-Vorschau | SH+SB | fehlt | S | aus den Item-Daten |
| „Not clickable“: unbrauchbare Items im Menü abdunkeln | SH | fehlt | S | wie das Strg+F-Abdunkeln (`SlotMarks`) |
| Builder's-Wand-/Ruler-Vorschau | SB | fehlt | S | |
| Gyrokinetic-/Fire-Veil-Radius | SH+SB | fehlt | S | |
| Harp-Helfer (Tasten, Zahlen) | SH | fehlt | S | 1 Taste = 1 Klick, ok |
| Abiphone: Taste zum Annehmen | SH | fehlt | S | Nische |
| Echte Uhrzeit, Limbo-Zeit | SH | fehlt | S | Kick-Timer da |
| FPS: ferne Entities, Rüstungsständer, Partikel, Rüstung anderer, Pet-Namen | SH | teilweise | S | „Sauberer Bildschirm“ erweitern |
| Eigene Textbox auf dem HUD | SH | fehlt | S | Nische |
| Backpack-Vorschau beim Hovern | SB | teilweise | S | Storage-Overlay zeigt alle Seiten |
| Normale Klicks als Shift-Klick (Equipment, Brauen) | SH | fehlt | – | sendet eine andere Klickart → Paket-Trick → nie |

## Chat

**Vorhanden:** Glas-Chat mit Kanälen (All/Public/Party/Guild), Kompaktierung mit Zähler, Reward-Blöcke in einer Zeile (Powder, Loot, Tree Gift,
Commission, Bestiary, Stash), Filter (Lobby, Watchdog, Ability/Mana, Combo, Warp, Freunde/Gilde, Heal, Autopet, Pads, Daily-Buffs, Dungeon
Breaker, Werbung), [Go] auf Koordinaten, Strg+Klick kopiert, Tab-Vorschläge (`/warp`, `/visit`, `/call`, `/p`, `/msg` …), Aliase, [Sacks]-Wert.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Eigene Chat-Regeln (Regex: ausblenden, ersetzen, Titel, Ton) | SB | fehlt | M | eigene Seite in `/sg`; Titel statt Chatzeile |
| Spieler-Chat-Format (Klammern, Level-Farbe, Rang, Ironman-/Bingo-Zeichen) | SH | fehlt | S | nur Anzeige |
| Chat-Suche + Zeitstempel | Recherche | fehlt | S–M | der Glas-Chat hat alle Zeilen |
| Chat-Peek-Taste | SH | teilweise | S | „Overlay when closed“ da |
| Mehr Filter: Dungeon (Boss-Dialoge, Schlüssel/Tür, Segen, Klassen), fremde Tode, Arachne, Show-off, Mimic, Winter-Geschenke, Fire Sale, Sack-Zeilen | SH+SB | teilweise | S | Formate: SkyHanni-REPO-Regexe (MIT) |
| Trank-Zeilen kompakt | SH | fehlt | S | |
| Tab-Vervollständigung: `/gfs` Sack-Items, `/show`, `/pv`, `/chapters`, RNG-Meter | SH+SB | teilweise | S | Sack-Namen aus `Sacks`/`Stock` |
| Party-Helfer: Mitglieder hervorheben, Klickleiste (Transfer, Warp, Kick, Allinvite), letzte Einladung per Taste | SH | fehlt | S | nur auf Klick/Taste |
| Markierte Spieler (Welt + Chat) | SH | fehlt | S | |
| Wörter-Sperrliste für den All-Chat | SH | fehlt | S | |
| Seltenheit in Pet-Drop-Zeilen, SB-XP-/Bits-Gewinne | SH+SB | fehlt | S | lieber als kurze Einblendung |
| Bestätigungs-Helfer (Taste klickt „[YES]“) | SB | fehlt | S | 1 Taste = 1 Klick |
| Dark-Auction-Gewinngebot | SH | fehlt | S | |
| Chat-Übersetzer | SH | fehlt | – | Dienst → nein (schickt Chat weg) |
| Party-Chat-Befehle (!pt, !warp, !allinvite auf fremde Nachrichten) | SH | fehlt | – | Automatik → nie |
| Reparty automatisch annehmen | SB | fehlt | – | Automatik → nie (ein Klick-Knopf ist ok) |

## Items & Preise

**Vorhanden:** NPC/Bazaar/BIN/Ø-BIN/Motes im Tooltip, Ironman-Schalter (nur NPC), Wert-Schätzung (3 größte Teile), Truhen-Wert, Museum + Helfer,
Erhalt-Datum, Stacking-Enchants, ID, Sterne/Salvage, Gem-Slot-Kosten, Kuudra-Prestige, Shop-Wert (Bits/Copper/Motes/Pelts/Essence), Cookie-Bits
mit Fame Rank, Pet-XP, Enchant-Farben, Reforge-Helfer + Schutz, Accessory Power, Tuning-Punkte, Sacks-Panel, Item-Liste, Rezepte R/U,
Experimente (Superpairs, Chronomatron, Ultrasequencer), Suche AH/BZ/Museum, Schild-Rechner.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Craft-Kosten im Tooltip + „craftbar jetzt“-Liste | SH+SB | teilweise | S | R-Panel zeigt have/need; Ironman: Material statt Coins |
| Essence-Shop + Sterne „bis Max“ | SH+SB | teilweise | S | Daten: NEU-REPO `essenceshops` (im Zip) |
| George-Preis für Pets | SB | fehlt | S | NPC → Ironman-tauglich; Daten: NEU-REPO prüfen |
| Dungeon-Item-Qualität / Floor | SH+SB | fehlt | S | aus den Item-Daten |
| Evolving Items (Zeit/Fortschritt) | SH+SB | fehlt | S | Jyrre, Dark Cacao Truffle … |
| Wert-Aufschlüsselung als Pop-up | SB | teilweise | S | Sterne, Reforge, Gems fehlen noch in der Schätzung |
| RNG-Meter-Menü (Fortschritt, gewähltes Item, Rest) | SH+SB | teilweise | S | Stored XP kennt die Slayer-Karte; Menü-Dump |
| Attribute-Overlay (Stufe, Shards bis Max) | SH+SB | teilweise | S | Hunting Box da |
| Accessory-Tooltip „fehlt in der Bag / kein Upgrade“ | SB | teilweise | S | Panel da |
| Kat-/Pet-Upgrade-Kosten, Fann-Training | SH+SB | fehlt | S | Daten: NEU-REPO prüfen |
| Stat-Zahlen farbig, Sterne als Zahl | SH | fehlt | S | |
| Leere Bonzo-/Spirit-Maske markieren | SH | fehlt | S | |
| Preis-Befehl `/sg price <item>` | SB | fehlt | S | Suche gibt es schon |
| Wardrobe-Set-Wert | SH | fehlt | S | Ironman: NPC-Wert |
| Trade-Fenster-Wert | SH | fehlt | S | Ironman: egal |
| Dye-Hex, Exotic-Erkennung | SH+SB | fehlt | S | Nische |

## Dungeons

**Vorhanden:** Secret-ESP (Truhen, Hebel, Wither Essence, Redstone-Key; geöffnete fallen raus), Bat-ESP, Starred-Mobs + Minibosse, Wither-/Blood-Key
mit Strahl, Reward-Chest-Wert/Kosten/Profit, Board (Zeit, Cleared %, Secrets, Team), Dungeon-Profit-Tracker.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Dungeon-Karte (Räume, Spieler, Haken, Secrets je Raum) | SB | fehlt | L | aus dem Map-Item, eigener Code |
| Score (S/S+), Titel bei 270/300, Crypts/Deaths | SB | fehlt | M | Formel = Spielfakten; Tab-Liste |
| Puzzle-Solver: Three Weirdos, Trivia | SB | fehlt | S | Antworten = Spielfakten; Besitzer fragen |
| Puzzle-Solver: Tic Tac Toe, Blaze, Creeper Beams, Ice Fill, Silverfish, Boulder, Teleport Maze | SB | fehlt | M | nur zeigen; Besitzer fragen |
| Puzzle-Solver: Waterboard | SB | fehlt | L | Besitzer fragen |
| F7/M7 Terminal-Löser + falsche Klicks blocken | SB+SH | fehlt | M | in 1.27 entfernt → Besitzer fragen |
| Device-Löser (Simon Says, Lights On, Arrow Align, Target Practice) + Goldor-Wegpunkte/-HUD | SB+SH | fehlt | M | nur zeigen |
| Spirit-Leap-Overlay (+ Tasten) | SB+SH | fehlt | S–M | Glas-Overlay; 1 Taste = 1 Klick |
| Party Finder: Level farbig, freie Klassen | SB+SH | fehlt | S | Menü-Dump |
| Croesus: ungeöffnet, Profit, Kismet, Limit | SB+SH | teilweise | S | `dungeon/RewardChest` wiederverwenden |
| Livid-Finder (F5/M5) | SB+SH | fehlt | S | |
| Wither-/Blood-Tür markieren | SB | fehlt | S | Schlüssel-ESP da |
| Mitspieler-Umriss nach Klasse, Low-HP-Warnung | SB+SH | fehlt | S | |
| Secret-Wegpunkte je Raum | SB | teilweise | L | Live-ESP da; Raumdaten nur LGPL → selbst erheben |
| Secret-Ton, Secrets je Spieler | SB+SH | fehlt | S | |
| Blood Camp: Bewegung, Timer | SB+SH | fehlt | S | |
| Mimic-/Prince-/Bat-Meldung | SB | fehlt | S | nur Titel, kein automatischer Party-Chat |
| Seltene Räume (Trinity, Tomioka, Duncan) | SB+SH | fehlt | S | |
| Splits-Karte (Zeiten je Phase) | SB | fehlt | S–M | |
| Death-Counter, Meilenstein | SH | fehlt | S | |
| F3/M3: Fire-Freeze-Timer, Guardian-Leben | SB+SH | fehlt | S | |
| Ausblenden: Soulweaver-Schädel, Healer-Orbs, Fee, Superboom, Revive-Steine, Segen | SB+SH | fehlt | S | FPS |
| Salvage-/Verkaufs-Markierung für Dungeon-Items | SB | fehlt | S | |
| Kismet-Zähler, Instanz-Cooldown | SH | fehlt | S | |
| Fel-Schädel, Deathmites hervorheben | SH | fehlt | S | |
| Dungeon-Hub-Rennen (Wegpunkte) | SH | fehlt | S | Nische |

## Slayer

**Vorhanden:** Titel (Boss, Slain + Zeit, Fail), BOSS SOON, Boss-Karte (Leben, Treffer, Zeit), Session-Karte (Kills, Zeiten, XP, RNG-XP), Glow/ESP/Linie,
fremde Bosse ausblenden, Mechaniken (Säule, Attunement, Eier, Pups, Köpfe, Beacon, TNT, Twinclaws, Mania, Steak), Bestzeiten, Level-ups,
Drops als Momente, Slayer-Mathe auf dem Board, Profit mit Quest-Kosten, Broodmother.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| RNG-Meter: Fortschritt %, gewähltes Item, Rest-XP | SH+SB | teilweise | S | Stored XP aus dem Chat bekannt; Maddox-Menü-Dump |
| Maddox-Menü: nicht abgeholte Belohnungen | SB | fehlt | S | |
| Drops am Boden benennen + Titel für teuren Pickup | SH | teilweise | S | Drops als Momente da |
| Unwichtige Mobs / Spawn-Mob-Namen ausblenden | SH | fehlt | S | FPS |
| Vampire (Rift): Effigy-Wegpunkte, Heil-Melone, Holy Ice | SB+SH | teilweise | S | Chips da; Effigy-Orte = Spielfakten |
| Blaze: richtiger Dolch, Feuergrube T3, Hellion-Zeilen | SH+SB | teilweise | S | Attunement + Säule da |
| Voidgloom: Yang-Glyphen, Laser-Timer | SB+SH | teilweise | S | Laser, Köpfe, Beacon da |
| Falsche Quest/Mobs für das Gebiet | SH | fehlt | S | |
| Kaputte Hyperion (ohne Wither Impact) | SH | fehlt | S | |
| SOS-/Warning-Flare: Zeit + Reichweite, Deployable abgelaufen | SH | teilweise | S | Power-Orb-Karte erweitern |
| Boss-Sounds stumm (Blaze, Wolf, Spider, Enderman) | SB+SH | fehlt | S | |
| Minibosse anderer Spieler melden | SB | fehlt | S | |

## Kuudra & Crimson Isle

**Vorhanden:** Miniboss spawning/down (nur in der Nähe), Pablos Blume, Vanquisher-Titel, Geysir-Viereck (Steaming-Hot Flounder), Golden-Fish-Timer,
Board (Reputation, Volcano, Magma-Boss, Kuudra-Welle/Tokens/Submerge), Kuudra-Truhen-Profit, Prestige-Kosten im Tooltip.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Kuudra-Wegpunkte: Supplies, Supply-Piles, Fuel, Safe Spots, Pearl, Ballista | SB | fehlt | M | Orte = Spielfakten, selbst messen |
| Kuudra-Glow + Leben, Danger-Warnung | SB+SH | fehlt | S | |
| Pfeilgift-Warnung (keins/wenig) | SB | fehlt | S | Inventar + Sacks |
| Interaktion mit Spielern im Kampf blocken | SH | fehlt | S | nur blocken, ok |
| Daily-Quests/Reputation-Helfer (Ziel, Ort, Item) | SH | fehlt | M | Daten: SkyHanni-REPO prüfen; Menü-Dump |
| Quest-Items aus dem Sack, Rescue-Mission-Wegpunkte | SH | fehlt | S | |
| Miniboss-Respawn-Timer | SH | teilweise | S | Titel bei Spawn/Down da |
| Dojo-Hilfen (je Prüfung) + Rang | SB+SH | fehlt | M | nur zeigen |
| Matriarch, Ashfang | SH | fehlt | S | Nische |
| Vanquisher an Party teilen | SH | teilweise | S | Titel da; Teilen nur per Klick |
| Exes/Wais/Zees-Hitbox, Sirih/Avorius | SH | fehlt | S | Nische |
| Nebel weiter weg | SB | fehlt | S | |

## Fishing

**Vorhanden:** Biss (Ring, Ton, Titel, Countdown), Bobber-Timer, Seecreature-Dashboard (Session/All-time), Cap-/5-Minuten-Alarm, seltene SC (Leben,
Glow, Kill-Zeit, Cinematic), Lootshare-/Totem-Ring, Totem-Zeit, Golden Fish, Trophy-Show + Sammlung, Geysir, fremde Haken/Chum/Spieler ausblenden,
kompakte Fangzeilen, Recap, Hotspots, Luft-Warnung, gute/großartige Fänge, Worm-Fishing in den Hollows.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Thunder-Sparks hervorheben | SH | fehlt | S | |
| Köder-Anzeige + Warnung (kein Köder) | SH | fehlt | S | |
| Seltene SC an die Party teilen ([Share]) | SH | fehlt | S | wie bei Diana; nur per Klick |
| Hotspot-Richtung/-Radar | SH | teilweise | S–M | nahe Hotspots da |
| Trophy: Odger-Gesamtzahl, Odger-Wegpunkt, Bronze/Silber-Duplikate kürzen | SH | teilweise | S | |
| Cocoon-Warnung bei Seekreaturen | SH | fehlt | S | |
| Shark-Zähler (Festival) | SH | fehlt | S | |
| Wurmloch-Ortung | SH | fehlt | S–M | neu bei SkyHanni; Fakten erst prüfen |
| Banshee/Flay-Partikel stumm/ausblenden | SH | fehlt | S | |
| Sulphur-Skitter-Box (Crimson) | SH | fehlt | S | |

## Farming / Garden

**Vorhanden:** Farming-Karte (Blöcke/s, Crops/h, Yaw/Pitch), Pest-ESP + befallene Plots + `/sg pests`, Plot-Grenzen, Besucher-Titel + Kostenkarte
(Copper pro Coin), Composter-Karte (Ironman: Bestand), Board (Plot, Pests, Spray, Besucher, Milestone, Jacob, Trapper), Jacob-Erinnerung,
Copper-Wert im SkyMart (Shop-Wert), Garden-Profit-Tracker.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Crop-Milestone-Karte: Fortschritt, ETA, Ø, Overflow | SH+SB | teilweise | S–M | Board-Zeile da; FEATURES-MAP „next“ |
| Rancher's-Boots-Speed-Presets + Speed-Anzeige | SB+SH | fehlt | S | Schild füllt sich erst nach eigenem Klick, ok |
| Maus-Sperre beim Farmen | SB+SH | fehlt | S | ignoriert nur die Maus |
| Besucher: Liste aller Besucher, Sack-Bestand, seltene Belohnung, „Craftable!“, Ablehnen-Schutz | SH+SB | teilweise | S–M | Ironman: Bestand statt Bazaar |
| Jacob's Contest: Crops/FF je Medaille, Statistik, Zorro-Schutz | SH | teilweise | M | Board + Erinnerung da |
| Pests: Cooldown/Timer, Spray-Ablauf, Pest-Trap voll/kein Köder | SH+SB | teilweise | S | Board-Zeilen da |
| Composter: leer-Warnung, Upgrade-Kosten | SH | teilweise | S | |
| Farming Fortune (echt, Aufschlüsselung) | SH | fehlt | M | Menü-Dump |
| Coins/h beim Farmen | SH+SB | teilweise | S | Crops/h da; Ironman: NPC |
| Garden-Level, Farming Weight | SH | fehlt | S | Leaderboard = Dienst → nein |
| Greenhouse: Wachstum, Ernte, Wasser, Mutationen, Paste-Vorschau | SH+SB | fehlt | M | Menü-Dump |
| DNA-Analyser-, Phantomleaf-Löser | SH | fehlt | M | Menü-Dump |
| Stereo Harmony / Vinyl-Pests | SH+SB | fehlt | S | |
| Plot-Widget mit Teleport, Plot-Menü markieren | SB+SH | teilweise | S | |
| Anita-Medaillen-Shop | SH | teilweise | S | Shop-Wert kennt Copper, keine Medaillen |
| Dicer-/Rüstungs-Drop-Zähler, Hoe-Level | SH | fehlt | S | |
| Warnung falscher Fungi-Cutter-Modus, Angel-Crop-Schutz | SH | fehlt | S | |
| Squeaky-Mousemat-Winkel, Crop-Startpunkt | SH | fehlt | S | |
| Trevor/Trapper: Tier durch Wände, Richtung | SH+SB | teilweise | S | Board (Pelze, Tier) da |
| Barn: Treasure-Hunter-/Hungry-Hiker-Löser, Glowing Mushrooms | SB+SH | fehlt | S | |
| Jacob-Kontest-Sync, Farming-Leaderboard | SH | fehlt | – | Dienst (elitebot) → nein |

## Mining

**Vorhanden** (fast alles): Commission-HUD + Guide, Hollows-Karte/Strukturen/Wände, Powder-Chests, Metal Detector, Wishing Compass, Nucleus-Karte
+ Routen, Fossil-Solver, Mineshaft-ESP (Mobs, Fossilien, Leichen + Schlüssel, Eingang), Leichen-Profit, Kälte, Ore-/Gem-ESP, Break-Timer mit Ping,
Scatha/Worm, Fetchur/Puzzler/Lift, HotM-Rechner, Deep-Caverns-Routen, Forge-/Ironman-Planer, Ghosts, Pristine, Goblin-Glow, Powder-Tracker,
Commission-Menü.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Geordnete Wegpunkte / Gemstone-Routen (Coleweight-Import) | SH+SB | fehlt | M | eigenes Format + Import |
| Glacite-Tunnel-Karte | SH | teilweise | M | `/sg area` über den Minen-Graph |
| Sky-Mall-Buff des Tages anzeigen | SH | fehlt | S | die Zeile wird heute nur versteckt |
| Precision Mining, Flowstate | SH | fehlt | S | |
| Mineshaft: Pity, Einsturz-Timer, „alle Leichen gefunden“ | SH | teilweise | S | Pity auf dem Board |
| Fossil-/Excavation-Profit | SH | fehlt | S | Ironman: NPC |
| Pickobulus-Vorschau | SB | fehlt | S | |
| Unzerstörbare Teppiche | SB | fehlt | S | |
| Star Cult / Fallen Star, Dark Monolith | SH | fehlt | S | |
| Aus-dem-Sack-Knöpfe (Forge, Ascension Rope, Suspicious Scrap) | SH | fehlt | S | 1 Klick = 1 Befehl |
| HotF vollständig | SH | teilweise | S | nur 2 Perks mit Kosten im NEU-Layout |
| Blockstärke-Befehl | SH | fehlt | S | |
| Sounds stumm (Hitze, Schatztruhe) | SH | fehlt | S | |
| Kommende Mining-Events (lobbyübergreifend) | SH | fehlt | – | Dienst (SkyHanni-API) → nein |
| Crystal-Waypoints teilen (Websocket) | SB | fehlt | – | Dienst → nein |

## Foraging / Hunting

**Vorhanden:** Foraging-Karte, TIMBER, Tree Gift (Momente, eine Zeile), Bäume durch Wände, Helix-Reihenfolge, Schutzbäume, Hideonleaf-/Hideonsun-Route,
Honeyhives (alle, Timer, `/sg hives`), Veilshroom, Wetter, Beacon leer, Lotterie, Lasso, Critter-ESP (Safari, Torrhus, Moonglade), Safari (Karte, Orte,
Guide, Kapsel-Flug + Vorhalt), Huntraps, Shards (Momente, Karte, Hunting Box).

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Moonglade-Beacon-Löser/Tuner | SH+SB | fehlt | M | Menü-Dump („Current color/pitch/speed“) |
| Tempel-Rätsel (Forest/Desert Temple) | SB | fehlt | M | Menü-/Block-Dump |
| Sweep-Overlay (welche Logs fallen) | SB | fehlt | M | |
| Rockmite-Hügel, Snoozle-Wände, Gemzie-Sockel | SB | fehlt | S | Blocktyp per `/sg dump nearby` |
| Attribute-Menü (`/am`): Overlay, Stufe als Zahl | SH | fehlt | S | Menü-Dump |
| Shard-Fusion-Anzeige + Tasten | SH | fehlt | S–M | 1 Taste = 1 Klick |
| Agatha-Coupon-Profit | SH | fehlt | S | Ironman: NPC |
| Foraging-Quest-Helfer | SH | fehlt | S | |
| Huntrap-Fehlklick-Schutz, Kapseln ausblenden | SH | fehlt | S | |
| Fusion-Maschine/Baum-Sound stumm | SH | fehlt | S | |

## Rift

**Vorhanden:** Board (Zeit, Effigies, Quests, Shen), Zeit-Titel (5/2/1 min, 30 s), Motes-Preis, Motes/h, Bloodfiend-Chips, Profit-Tracker.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Enigma-Soul-Wegpunkte (+ gefundene) | SH+SB | fehlt | M | Orte: SkyHanni-REPO/NEU-REPO prüfen, sonst Spielfakten |
| Mirrorverse: Tanzraum, Lava-Labyrinth, Upside-Down-/Laser-Parkour | SH+SB | fehlt | M | Routen = Spielfakten |
| Hervorheben: Larven, Odonata, Blobbercysten, Vermin, Splatter-Herzen, Motes-Orbs | SH+SB | fehlt | S | |
| Agaricus-Countdown, Volt-Crux-Warnung, Ubik-Würfel-Timer | SH | fehlt | S | |
| Living-Metal-Fortschritt + nächster Block, Crux-Talisman | SH | fehlt | S | |
| Blood-Effigies: Orte der inaktiven | SH+SB | teilweise | S | Board zeigt den Status |
| Kloon-Hacking-Löser | SH | fehlt | S | |
| Bacte, Sun Gecko, Timite, Wilted Berberis, Crafting Room, Rift-Rennen | SH | fehlt | M | je ein eigener Helfer |
| McGrubber-Stacks | SB | fehlt | S | |
| Transfer-Truhe: nicht übertragbare ausblenden | SH | fehlt | S | |

## Events (Diana, Hoppity, Jerry, Spooky, Century Cake …)

**Vorhanden:** Diana (Karte, Titel, [Share], Inquisitor-Wegpunkt), Hoppity (Eier, Hasen, Duplikate, Barn voll, Karte), Chocolate Factory (Karte, beste
Investition, Strays, Time Tower), Event-Erinnerungen, Kalender in Ortszeit, Board-Zeilen (Spooky, Jerry, New Year, Zoo, Carnival, Dark Auction …),
Mayor mit Countdown.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Diana: Burrows durch Wände, Guess aus der Spaten-Spur, Pfad, nächster Warp | SH+SB | teilweise | M | Warp nur per Taste |
| Diana: Griffin-Pet-Warnung, Profit-Tracker | SH | teilweise | S | Coins/Feathers auf der Karte |
| Hoppity: Ei-Ortung (Egglocator), fehlende/doppelte Ei-Orte | SH+SB | fehlt | M | Orte: SkyHanni-REPO prüfen |
| Chocolate Factory: Upgrade verfügbar, Time-Tower-Ende, Hitman, Kollektion | SH+SB | teilweise | S | |
| Carnival: Ticket-Erinnerung, Ziele, Zombie Shootout, Catch a Fish, Fruit Digging | SH+SB | fehlt | M | FEATURES-MAP „next“ |
| Jerry: Jerries hervorheben + Linie, Jerry-Timer | SH+SB | fehlt | S | |
| Jerry's Workshop: Frozen Treasure, Geschenke-Tracker, Reindrake | SH | teilweise | S | Frozen-Treasure-Zeilen kurz da |
| Spooky: Primal Fear (Timer, Löser), Trick-or-Treat, Mathe-Lehrer | SH+SB | fehlt | S | |
| New-Year-Cakes (fehlende Jahre, Erinnerung) | SH+SB | fehlt | S | |
| Century/Jubiläum: Raffle-Aufgaben, Tickets | SH+SB | fehlt | S | |
| Bingo-Karte | SH | fehlt | M | Nische (Bingo-Profil) |
| Sommer: Beach Balls, Fishy Treats | SH | fehlt | S | Nische |

## Minions & Private Island

**Vorhanden:** Minion-Karte (nächste Stufe, have/need), Minion-Stufe als Zahl, Truhen-Wert in Minions, Board (Flugzeit, Redstone).

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Hopper: Coins/Tag, zuletzt geleert | SH | fehlt | S | Ironman: NPC |
| Minion-Name mit Stufe, zuletzt geöffneten markieren | SH | fehlt | S | |
| Craftbare Minions aus dem Bestand | SH | fehlt | S | Ironman: wichtig; Rezepte da |
| „Minion voll“-Erinnerung | Recherche | fehlt | S | Insel-Phase 1.57 |
| Skill-XP aus dem Minion-Lager | SH | fehlt | S | |
| Inferno-Minion-Profit | SH | fehlt | S | Ironman: NPC |
| Mob-Namen bei Minions ausblenden | SH | fehlt | S | FPS |
| Teleport-Pads: Namen, Nummern | SH | fehlt | S | |
| Beacon-Power, aktiver Effekt | SH | fehlt | S | |
| Pickaxe-Fähigkeit auf der Insel blocken | SH | fehlt | S | |

## Bazaar / AH (Ironman: egal)

**Vorhanden:** Titel bei gefüllter Order / verkaufter Auktion, Suche AH/BZ, Preise im Tooltip.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Fancy AH-Browser | SB | fehlt | L | Ironman: egal |
| Outbid-Warnung, Auktionen färben | SH | fehlt | S | Ironman: egal |
| Underbid-Preis kopieren | SH+SB | fehlt | S | Ironman: egal |
| Beste Verkaufsmethode, Materialien aus dem BZ craften | SH | fehlt | S | Ironman: egal |
| Bazaar-Schnellmengen, Reorder-Helfer, Order-Karte | SB | teilweise | S | Ironman: egal |
| Preisvergleich AH, Max-Items mit Purse, Tageslimit | SH | fehlt | S | Ironman: egal |
| Coflnet-Suche / Preis-Webseite | SH | fehlt | – | Ironman: egal; Dienst |

## Misc

**Vorhanden:** End (Zealots, Special, Drache, Ender Nodes, Final Destination), Custom-Mob-ESP (jeder Name), eigene Damage-Zahlen, Geister,
Experimente, Kick-/Server-Titel, Booster Cookie, Fullbright.

| Feature | SH/SB | SkyGlass | Aufwand | Hinweis |
|---|---|---|---|---|
| Profile Viewer + Net Worth | SB | fehlt | L | Hypixel-API-Key / Dienst → eher nein |
| Discord Rich Presence | SH+SB | fehlt | S | lokal, optional |
| Item-Anpassung (Name, Farbe, Trims, Modelle, Glint, Köpfe) | SB | fehlt | M | Kosmetik, nur lokal |
| Config-Sicherungen | SB | teilweise | S | Sicherung vor 1.48 da |
| Spider's Den: Relics | SB | fehlt | S | Orte = Spielfakten |
| Arachne/Area-Bosse: Spawn-Timer, Linie, Highlight | SH | teilweise | S | Highlight per Custom-Mob-ESP möglich |
| End: Protector-Ort, Drachen-Profit/-Gewicht, Superior-Titel | SH+SB | teilweise | S | |
| Summoning-Mobs (eigene markieren, Namen) | SH | fehlt | S | |
| Experimente: ULTRA-RARE-Buch, Guardian-Warnung, Dry-Streak, Profit | SH | teilweise | S | |
| Kleinzähler: Legion/Bobbin', Crown of Avarice, Frog Mask, Draconic Sacrifice | SH | fehlt | S | Nische |
| `/sg wiki <text>`, `/sg calc` | SH | fehlt | S | |
| Automatisch SkyBlock beitreten | SH | fehlt | – | Automatik → nie |
| Mehrere Befehle auf eine Taste („Inventar aus den Sacks füllen“) | SH | fehlt | – | Makro → nie |

## Nie / nicht ohne fremden Dienst

- **Nie** (Projektregel): Party-Chat-Befehle auf fremde Nachrichten, Auto-Reparty, automatischer Party-Chat (Mimic/Leap), Auto-SkyBlock-Join,
  mehrere Befehle auf eine Taste, Klickart umdeuten (Shift-Klick-Remaps).
- **Dienst → nein:** Chat-Übersetzer, kommende Mining-Events (SkyHanni-API), Crystal-/Secret-/Ei-Wegpunkte per Websocket, Farming-Leaderboard und
  Kontest-Sync (elitebot), Profile Viewer (API-Key).
- **Besitzer fragen:** Dungeon-Puzzle-Solver und F7-Terminal-Löser (früher bewusst weggelassen bzw. in 1.27 entfernt).
