# SkyGlass 5.3: 5 Phasen – was SkyHanni und Skyblocker noch mehr haben (Plan, 6.12.2026)

**Erschienen am 6.12.2026 als 5.3.**

Wunsch des Besitzers (6.12.2026): „Implementiere noch fehlende Features von SkyHanni und Skyblocker in 5 Phasen, plane erst, danach –
wenn ich sage – Release 5.3.“

## Grundlage

- **Neu verglichen am 6.12.2026:** SkyHanni `docs/FEATURES.md` (ganz gelesen), Skyblocker `README.md` und Modrinth-Seite gegen den
  Katalog von SkyGlass (`build/catalog-tree.txt`), `CHANGELOG.md` und `docs/DATA-FEATURES.md`; wo der Katalog nichts hat, auch im Code
  gesucht. **Kein Code der beiden geöffnet** (LGPL, Regel 1 in `CLAUDE.md`).
- **Ergebnis:** Fast alles Fehlende stand schon im 20-Phasen-Plan vom 5.12. (`docs/PHASES-5X.md`, Lückenlisten `docs/gap/`). In 5.2
  ist gebaut, wofür es Aufnahmen gab; **was übrig ist, wartet meist auf Menü-, Chat- oder Welt-Aufnahmen, nicht auf Code.** Die Phasen
  unten sind deshalb nach Aufnahme-Paketen geschnitten: ein Paket Menüs, eine Phase.
- **Neu dazugekommen** (nicht im alten Plan): NPC-Shops mit „kannst du dir leisten“, Kat-Kosten im Pet-Tooltip, Bits-Zeile, Experiment-
  Belohnungen in einer Zeile, Titel ohne Guardian-Pet am Experimentiertisch, Pesthunter-Werte.

**Bleibt draußen** (seine Entscheidungen): Dungeons und Kuudra · Rancher's Boots · alles, was für den Spieler spielt (Makros, Klicken,
selbst gesendete Antworten) · Chatzeilen von SkyGlass für Infos · neue HUD-Karten ohne sein Ja · was nur mit Bazaar/AH geht. Im alten
Plan bewusst gestrichen und nicht wieder geplant: Hacken-Level im Tooltip, Fungi-Cutter-Modus, Sprayonator-Hinweis, Stat-Farben, zweite
Wiki-Taste (das offizielle Wiki ist zu), Luftbalken, exotische Farbnamen.

## So läuft es

- **Eine Phase = ein Test-Build** in alle Instanzen (die private Jar in seine Spiel-Instanzen, 26.3 in SkyGlass). Die Version bleibt
  5.2, bis er „Release 5.3“ sagt. Danach kurz auf Deutsch: was neu ist, was nicht auf Hypixel getestet ist – und die Frage „Phase N+1?“.
- **Aufnahmen:** Was ein Menü oder eine Chatzeile genau zeigt, kommt vom echten Server (Strg+Shift+D im Menü speichert es unter
  `config/skyglass/menus/`, Chat steht im Spiel-Log). **Ohne Aufnahme wird nicht geraten.** Jede Phase nennt, was er einmal öffnen soll;
  was schon aufgenommen ist, steht dabei.
- Jede Phase endet mit: Tests für die reine Logik, `CHANGELOG.md` unter `## Next`, Katalog-Eintrag je Einstellung genau einmal, Wert in
  `default-config.json`, ehrliche Liste „ungetestet auf Hypixel“.
- **Release 5.3 nur auf sein Wort:** dann `version=5.3`, `## Next` → `## 5.3 - …`, Build mit `-PnoPrivate`, Commit, CI grün, Tag `v5.3`.

## Die Phasen

### 1 – Menüs mit Daten: Guides, Widgets, Shops, Minions
Was jeder fast täglich öffnet. Alles im Menü selbst (Rahmen, Zahlen auf Slots, Lore-Zeilen), keine Karte.
- **SkyBlock Guide** und **„Ways to gain SkyBlock XP“**: offene Aufgaben umrahmt, Prozent je Kategorie auf dem Icon (S).
- **Power Stones Guide:** gelernt / fehlt (S).
- **Tablist Widgets** (`/widget`): an grün, aus rot – und die Widgets, die SkyGlass liest, markiert (S).
- **NPC-Shops:** was du dir leisten kannst, umrahmt; „kostet · du hast“ in der Lore – für Ironman (S).
- **Minion-Menü:** Münzen pro Tag im Hopper, wann zuletzt geleert, Skill-XP beim Einsammeln; Schutz vor dem falschen
  Inferno-Treibstoff – Daten aus dem SkyHanni-REPO (MIT) (S–M).
- **Kat:** Kosten fürs nächste Pet-Upgrade im Pet-Tooltip – Münzen, Materialien mit deinem Bestand, Tage – aus dem NEU-REPO (MIT) (S–M).
- **Quick-Craft-Schutz** (SkyHanni-REPO) (S). **Bits:** Board-Zeile „Bits verfügbar“, Titel bei 0, „+N Bits“ im Cookie-Tooltip (S).
- **Kleinkram:** George-Preis, Wishing-Compass-Nutzungen, Essence- und Community-Shop-Stufen, Wert eines Wardrobe-Sets, Füllstand des
  Hubs (je S).
- *Aufnehmen:* SkyBlock Guide (mit Unterseiten), Ways to gain SkyBlock XP, Power Stones Guide, `/widget`, ein Minion-Menü, Kat.
  *Schon da:* Agatha, Brynmor, Community Shop, Booster Cookie, Sun Gecko Essence Shop, Bits Shop.
- **Stand 6.12.2026, Teil 1 gebaut:** Shops (Rahmen, „du hast“), Wert eines Wardrobe-Sets; die Aufnahme nimmt jetzt die Menüs aller
  fünf Phasen von selbst auf (private Ausgabe, bis 200 Menüs).
- **Teil 2 gebaut (6.12.2026):** SkyBlock Guide und Tasks (Prozent, Haken, offene umrahmt), `/widget` (an grün, aus rot, Punkt bei
  dem, was SkyGlass liest), Quick-Craft-Schutz, Bits (Board-Zeile, Titel bei 0, „+N Bits“ am Cookie). SkyBlock-Leveling-Zahlen gab es
  schon in 5.2. **Noch offen, wartet auf Aufnahmen:** Power Stones Guide, ein Minion-Menü, Kat, George, ein Essence-Shop mit Stufen,
  Community Shop „Account & Profile Upgrades“, Hub-Auswahl; Craft Item mit gefülltem Quick-Craft-Platz (Strg+Shift+D), um den
  Namen dort zu prüfen.

### 2 – Garden-Menüs
- **Crop Milestones:** Stufe je Crop als Zahl, Balken bis Max (S).
- **Crop Upgrades, Greenhouse Upgrades, Chips, Composter Upgrades:** Stufe als Zahl, nächste Kosten mit deinem Bestand, Bezahlbares
  umrahmt; Organic Matter und Fuel als Zahl (SkyHanni-REPO `Garden.json`, liegt schon bei) (S–M).
- **Jacob's Farming Contests:** nicht abgeholte Belohnungen umrahmt, Medaillen in Farbe, Zeiten in deiner Uhrzeit, Fortune je Medaille
  (S–M).
- **Greenhouse:** Wachstumszyklus, erntereife und gegossene Pflanzen umrahmt (M).
- **Plots:** Zustand und Preis im Plot-Menü; Garden-Level über 15; Board-Zeilen Harvest Feast und Atmospheric Filter; Titel, wenn der
  Spray ausläuft (je S). **Zorro's Cape:** Schutz beim Abholen der Jacob-Belohnungen (S).
- *Aufnehmen:* Crop Milestones, Crop Upgrades, Composter Upgrades, Jacob's Farming Contests, Greenhouse, Plots, SkyMart / Chips.
- **Stand 6.12.2026:** aufgenommen: Desk, Garden Milestones, Garden Upgrades (beides nur Zwischenmenüs), Composter. Gebaut:
  Composter-Zahlen (Organic Matter, Fuel, Compost). Das Greenhouse ist bei ihm gesperrt („Staying Informed“) – entfällt vorerst.
  Nebenbei auf seinen Wunsch: die „Fishing session“-Karte entfernt.
- **Stand 6.12.2026, zweite Runde:** aufgenommen: Crop Milestones, Crop Upgrades, Garden Levels, SkyMart (+ Farming
  Tools, Farming Essentials), Configure Plots, Jacob's Farming Contests. Gebaut: Stufe als Zahl in Crop Milestones und Crop Upgrades
  (grün am Maximum); Plots mit Pests rot umrahmt, mit Anzahl; SkyMart: Copper zählt bei „was du bezahlen kannst“ (vom Board);
  Jacob: die nächsten Contests mit Uhrzeit und „in 25m“.
  **Nicht gebaut, und warum:** Composter Upgrades – nicht aufgenommen. Jacob-Belohnungen, Medaillen, Zorro's Cape – auf dem Profil
  noch an keinem Contest teilgenommen („You haven't participated“), also keine Aufnahme davon. Balken bis Max bei Crop Milestones –
  alle Crops sind bei ihm am Maximum, den Text davor gibt es nicht als Aufnahme. Garden-Level über 15: die Zahl unter „Max level
  reached!“ zählt ab dem Anfang der letzten Stufe (bei den Crop Milestones nachgerechnet: Total minus diese Zahl ist die Summe der ersten
  45 Stufen, nicht aller 46); ein „Level 60“ daraus wäre eine erfundene Regel, also nicht gebaut. Plot-Preise – alle Plots sind frei. Chips-Stufen – das Chips-Menü
  fehlt. Harvest Feast, Atmospheric Filter, Spray – nichts davon in seinen Logs.

### 3 – Slayer, Kampf, Inselbosse
- **RNG Meter:** gewähltes Item umrahmt, Bosse bis dahin im Tooltip, Titel, wenn nichts gewählt ist (S–M).
- **Maddox:** nicht abgeholte Level-Belohnungen umrahmt (S). **Blaze-Dolch:** Zustand auf der Boss-Karte (S–M).
- **Inselbosse** auf der vorhandenen Boss-Karte mit Countdown bis zum nächsten: Magma Boss, Crimson-Minibosse, Drachen (M).
- **Orb-Karte:** Flares mit drin; Titel zum Setzen von Orb, Umbrella, Laterne (S–M).
- **Zahlen:** Crimson-/Terror-Stacks neben den Balken; Endstone Protector Phase und Ort; Drachen-Gewicht (je S).
- **Einzelne Trank-Effekte** mit Titel kurz vor dem Ablauf (M).
- *Aufnehmen:* RNG Meter, Maddox, Active Effects (`/effects`); Chat beim Blaze-Kampf und bei den Inselbossen (steht im Log, wenn er
  sie spielt).
- **Stand 6.12.2026 (vorgezogen vor Phase 2, sein Wunsch):** aus seinen Spiel-Logs gebaut: Titel, wenn Orb oder Laterne ausläuft;
  Titel einmal pro Sitzung, wenn der RNG Meter nur „Stored XP“ sammelt; Endstone Protector (Titel beim Beben, ~20 s vorher). Schon
  da: Drachen-Titel, Dragon/Eyes/Protector-Phase auf dem Board, RNG-Meter-XP auf der Slayer-Karte, Dolch-Titel (Hellion).
  **Wartet auf Aufnahmen:** RNG-Meter-Menü und Maddox (Menüs öffnen – die private Ausgabe nimmt sie selbst auf), `/effects` mit
  laufenden Tränken, ein Blaze-Kampf und der Dolch im Inventar (Strg+Shift+D in einem Menü), Magma Boss und Crimson-Minibosse (Chat
  im Log), Flares (kurz beschreiben oder Video), die Crimson-/Terror-Stacks in der Aktionsleiste (Screenshot). Drachen-Gewicht und
  Protector-Ort: keine Quelle für die Zahlen und Orte – nicht gebaut.

### 4 – Skills: Foraging und Hunting, Mining, Fishing
- **Moonglade-Beacon:** zeigt bei „Tune Frequency“, was an jedem Regler einzustellen ist – du klickst selbst (M).
- **Attribute:** Stufe als Zahl auf dem Slot, ausgeschaltete markiert, Hunting-Box-Shards bereit zum Syphonen umrahmt (S).
  **Fusion-Maschine:** Ergebnis und Zutaten aus SkyAttributes Fusionsdaten (M). **Sweep-Vorschau:** welche Logs der nächste Schlag
  nimmt, nur in Sicht (M).
- **Mining:** Flowstate-Serie neben der Hotbar · Pickobulus-Vorschau (in Sicht) · Fallen-Star-Cult-Countdown als Board-Zeile · Powder je
  Truhe · Glacite Powder im Fossil Excavator · Precision-Mining-Punkt markiert (je S–M).
- **Fishing:** Hotspot-Radar-Schätzung · Thunder Sparks · Titel, wenn die Thunder Bottle voll ist · Trophäen-Summe bei Odger · Lava wie
  Wasser (je S–M).
- *Aufnehmen:* Tune Frequency, Fusion-Maschine, Fossil Excavator, Odger; Partikel bei Precision Mining und Hotspot Radar (kurz
  beschreiben oder Video).
- **Stand 6.12.2026:** aufgenommen waren Attribute Menu, Hunting Box und Confirm Fusion. Gebaut: im Attribute Menu die Stufe als Zahl
  (grün bei 10), ausgeschaltete rot umrahmt; in der Hunting Box die Anzahl je Shard (grau, wenn das Attribut voll ist oder der Shard
  nicht gesyphont werden kann), grün umrahmt, wenn genug für die nächste Stufe da ist. Schon da: Titel, wenn die Thunder Bottle voll ist.
  Ausgeschaltet war in der Aufnahme kein Attribut („Enabled: Yes“ bei allen): als aus gilt jedes andere Wort. „Bereit zum Syphonen“
  liest die Zeilen der Hunting Box aus dem SkyHanni-REPO („Syphon 4 shards to level up!“) – bei ihm waren alle Shards voll.
  **Wartet auf Aufnahmen:** Tune Frequency (Moonglade-Beacon), das Menü der Fusion-Maschine (nur die Bestätigung ist da), Fossil
  Excavator, Odger. In seinen Logs steht nichts zu Flowstate, Pickobulus, Fallen Star Cult, Powder aus Truhen, Thunder Sparks und
  Hotspots – ohne Chatzeilen, Partikel oder Menü nicht gebaut. Sweep-Vorschau: braucht die Regel, wie viele Logs ein Schlag nimmt –
  keine Quelle. Lava wie Wasser: offen (ein Eingriff ins Zeichnen der Welt; die Lava im Akzent-Ton gibt es schon).

### 5 – Events, Chat, Skill-Ziele
- **Hoppity's Collection:** gefunden / fehlt, Voraussetzung erfüllt, Resident- und Hotspot-Hasen umrahmt (M).
- **Chocolate Factory:** Titel für den Time Tower, Amortisation eines Upgrades im Tooltip, Schokolade bis zum Prestige (S–M).
- **Carnival:** Fruit-Digging-Löser (markiert, du gräbst), Lampen-Timer im Zombie Shootout, Ticket-Erinnerung (M).
- **Great Spook:** Antwort als Titel (nie gesendet), Primal-Fear-Timer (S–M).
- **Chat** – nur Hypixels eigene Zeilen: Trank-Zeilen zusammengefasst; Hub-, Powder- und Winter-Geschenk-Zeilen ausgeblendet; Seltenheit
  in PET-DROP-Zeilen; Experiment-Belohnungen in einer Zeile; Titel, wenn du den Experimentiertisch ohne Guardian-Pet öffnest (je S).
- **Skills:** Level über dem Maximum, Zeit bis zum nächsten Level, eigenes Ziel als Board-Zeile (M).
- *Aufnehmen:* Hoppity's Collection, Chocolate Factory, die Carnival-Spiele und die Great-Spook-Fragen, wenn sie laufen.
- **Stand 6.12.2026:** aufgenommen waren nur Calendar and Events und Your Skills; aus den Logs die Experiment-Zeilen („You claimed the
  Superpairs rewards!“). Gebaut: die Experiment-Belohnungen in einer Zeile, die beim Abholen wächst. Schon da: die Uhrzeit statt „Starts in“
  im Kalender (`events/EventPanel`; eine zweite Fassung davon ist am selben Tag wieder raus), Zeit bis zum nächsten Skill-Level (Board, „Skill XP per hour“), Chocolate-Factory-Zeilen
  ausblenden.
  **Nicht gebaut:** Hoppity's Collection, Chocolate Factory, Carnival, Great Spook, Experimentiertisch ohne Guardian – nicht
  aufgenommen (die Events liefen nicht). Trank-, Hub-, Powder-, Winter-Geschenk- und PET-DROP-Zeilen – keine in seinen Logs. Skill-Level
  über dem Maximum – eine erfundene Regel (keine seiner Skills ist am Maximum).
- **Nachgezogen (6.12.2026, sein „Ja, holen“):** eigenes Skill-Ziel als Board-Zeile – `/sg goal farming 30`, „Farming 30 · 1.2M XP“
  und beim Trainieren die Zeit; was er hat, aus Your Skills und der Aktionsleiste, je Profil. XP je Level: NEU-REPO
  `constants/leveling.json` (MIT) als `data/skill_levels.json` mit Lizenz; jede Zahl der Your-Skills-Aufnahme passt dazu.

### Zusatz – Farming nach SkyHanni (6.12.2026, sein Wunsch mit dem Ordner SkyHanni-beta)

Gelesen: nur `docs/FEATURES.md` des Ordners (LGPL: kein Code); die Texte des Spiels aus Aufnahmen, Logs, seinen gespeicherten Tools und
`constants/regexesModern.json` / `Garden.json` des SkyHanni-REPO (MIT). Alles im Paket `garden/`.

- **Gebaut:** eigene Icons (`tools/icons/farming.html` → `textures/gui/farming.png`, Master in `docs/brand/farming-icons/`,
  `FarmIcons`); Tasten beim Farmen (`FarmKeys`, `mixin/KeyMappingMixin`); Loadout-Titel (`Loadouts`); Karten Crop Milestone, Pests,
  Contest, Visitors, Composter (`GardenHud`, Zahlen in `CropCounts`, `Contests`); Farming-Karte mit Fortune, Tool-Level, Heute
  (`ToolLevel`, `FarmLog`); Rare Crops und Crop Fever (`FarmLuck`); Lane-Ende (`LaneEnd`); Spray je Plot, Personal Best, Farm-Zeit am
  Besucher (`CropForms`), Angel-Schutz, zwei Chat-Schalter, Stufen in Composter Upgrades. Je Profil gespeichert: `GardenState`.
- **Nachgezogen (sein „Ja, bauen“):** Farming Weight und Ranglisten (`FarmWeight`, `EliteRanks`, `RanksScreen`). Elites Bedingungen
  verlangen für öffentliche Projekte vorher eine Erlaubnis – Gesamtgewicht, Rang und Ranglisten gibt es deshalb nur im privaten Build, in
  allen Ausgaben nur das Gewicht pro Stunde. Wie man fragt und was danach zu tun ist: `docs/ELITE.md`.
- **Nicht gebaut:** Wegpunkt zum
  Farm-Anfang („keine Wegpunkte“, 5.12.) · Anita-Shop, Medaillen/Fortune je Contest, Logbuch, Pesthunter-Shop, Squeaky Mousemat, Fortune-
  Aufschlüsselung, Greenhouse (Menüs fehlen oder sind gesperrt) · Dicer-Drops (Text nirgends belegt) · Tempo-Vorgaben (Rancher's Boots).
- **Nebenbei gefunden:** `/sg goal` gab es doppelt (Slayer-Ziel und Skill-Ziel) – jetzt ein Befehl; ein einzelner Pest und Pests in der
  Scheune wurden nicht erkannt; die große Zahl einer Karte verlor Ziffern, wenn sie nicht passte (Farming-Karte ab 1 Mio. Crops/h, auch in
  5.2) – jetzt wird sie kleiner (`Widget.heroScale`).
- **Titel:** alle teilen sich einen Platz (`gui/Titles`, der neuere löscht den älteren). Was warten kann, fragt vorher `Titles.busy()`.
- **Plätze der Karten:** `GardenHud.spot` – gerechnet für 960 × 540 GUI-Pixel mit seinen Plätzen (Farming, Profit 196 breit, Scoreboard,
  Live player); der Test `theCardsStandClearOfEachOther` hält das fest.

### Zusatz – Zwei Themes (6.12.2026, sein Wunsch: „sehr professionell, aber in jeder Art unterschiedlich“)

- **Gebaut:** Glassy neu gezeichnet und Classic neu (`gui/Theme`, `Glass.surface`/`window`/`scale`/`meter`, `ui/Widget`, `ui/Controls`,
  `overlay/OverlayStyle`); eigene Schrift in Glassy (`gui/Letters`, `mixin/FontMixin`, Russo One, SIL OFL 1.1); alle HUD-Karten, alle eigenen
  Fenster. Schalter: `Appearance > Look`. Maße und Regeln: `docs/REDESIGN.md`, `CLAUDE.md`.
- **Umgebaut, weil sie eigene Zeichnungen hatten:** Angel-Karte (jetzt ein `Widget` mit kleinem Diagramm), Pet (Ring aus Zellen; Classic als
  Text), Trophäen, Hollows-Karte, Slayer-Boss und Minibosse, Abbau-Timer, Shuriken, Sprechblase des Agent-Pets, Fenster von Planer, Routen,
  Item-Suche, Rezepten, KI-Chat, Rollen, Diana-Profil.
- **Geprüft:** gezeichnet mit dem echten Code (`look/LookTest`, Bilder in `build/look`), **nicht im Spiel**. Nicht gezeichnet: Tab-Liste, Chat,
  Titel, Markt-Fenster, Wardrobe/Equipment (ihr Stil ist der der Storage-Vorschau).
- **Auf dem HUD von Classic gilt die Spielschrift:** wer ein Resource Pack mit eigener Schrift hat (er selbst: Aetherion), sieht dort diese.
- **Nach dem Release:** die Fenster von Classic sind neu (flach und modern statt Minecraft-Knöpfe, `CHANGELOG.md` unter `## Next`).

## Was er entscheidet

Ohne sein Ja wird das nicht gebaut:
- **Rift-Paket** (alter Plan, Phase 19) – nur, wenn er Rift spielt.
- **Profil-Betrachter `/pv`** über den SkyGlass-Dienst (der Hypixel-Schlüssel liegt dort schon als Secret) (L).
- **Discord-Status** (M, Bibliothek in der Jar).
- ~~Farming Weight und Ranglisten~~ – gebaut am 6.12. (öffentlich erst mit Elites Erlaubnis, `docs/ELITE.md`).
- **Wegführung nach Namen auf jeder Insel** (SkyHanni-REPO-Inselkarten): am 5.12. hieß es „keine Wegpunkte und Routen“.
- **Schädlings-Schätzung aus dem Vacuum** (ein Wegpunkt, ginge auch in der Store-Ausgabe ohne ESP).
- **Equipment neben dem Inventar** (braucht Platz am Menü).
- **Aussehen nur für dich und Schnellknöpfe** (alter Plan, Phase 18).

Fünf SkyHanni-Einträge nennen nur einen Namen, ohne zu sagen, was sie tun: Lotus Atoll support, Charmed Visitor Display, Crop Fever,
Wormhole locator, Avorius helper – erst ansehen, dann entscheiden.

## Reihenfolge und Umfang

1 trifft jeden jeden Tag, 2 den Garden, 3 den Kampf, 4 die Skills, 5 die Events (die nur zu ihrer Zeit laufen). Jede Phase kann
vorgezogen werden – am schnellsten die, deren Menüs er gerade aufnehmen kann. Grob: rund 70 Bausteine, davon etwa 50 S, 18 M, 2 L.
