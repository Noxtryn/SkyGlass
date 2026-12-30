# SkyGlass 5.x: 20 Phasen – was SkyHanni und Skyblocker haben und SkyGlass noch nicht (Plan, 5.12.2026)

Wunsch des Besitzers (5.12.2026, sinngemäß): „Nichts mit Wegpunkten oder Routen. Scanne SkyHanni und Skyblocker, dann SkyGlass, und
plane Phasen 1–20 mit fehlenden Features, die man von den beiden übernehmen kann.“

## Grundlage

| Was | Stand | Quelle |
|---|---|---|
| SkyGlass | 5.1 + Rekorder: 42 Seiten, 137 Gruppen, 599 Einträge im Katalog | `settings/Catalog*.java` |
| SkyHanni (beta) | **259 Lücken** in 16 Bereichen | nur `docs/FEATURES.md` gelesen → `docs/gap/skyhanni.md` |
| Skyblocker (26.3) | **110 Lücken** in 19 Bereichen | nur `FEATURES.md`, `README.md`, `lang/en_us.json` gelesen → `docs/gap/skyblocker.md` |

**Kein Code der beiden wurde geöffnet** (beide LGPL, harte Regel 1 in `CLAUDE.md`): gelesen wurde, *was* es gibt, nicht *wie* es gebaut
ist. Jede Zeile der beiden Listen wurde vor „fehlt“ per Suche im SkyGlass-Code gegengeprüft. `docs/GAP-LIST.md` (27.11., gegen 1.56.3)
ist damit überholt.

Viele Einträge der beiden Listen meinen dasselbe (Besucher-Einkaufsliste, Slot-Zahlen, Strahler-Löser, Underbid …). Zusammengeführt
bleiben rund **300 einzelne Bausteine**; die Phasen unten bündeln sie nach Thema.

**Bleibt draußen** (seine Entscheidungen): Dungeons und Kuudra · Rancher's Boots · alles, was für den Spieler spielt (Makros,
Auto-Annehmen, selbst gesendete Antworten) · Crowd-Daten und fremde Server (Elite-Ranglisten, geteilte Wegpunkte, Übersetzer) ·
Wegpunkte und Routen · Entwickler-Optionen.

## So läuft es

- **Eine Phase = ein Test-Build** in die Instanzen, danach kurz auf Deutsch: was neu ist, was nicht im Spiel getestet ist, und
  „Phase N+1?“. Kein Commit, Tag oder Push ohne sein Wort.
- **Alles an Ort und Stelle** (Regel aus `CLAUDE.md`): Tooltip-Zeile, Zahl auf dem Slot, Zeile auf dem Scoreboard, Titel. **Eine neue
  HUD-Karte gibt es nur mit seinem Ja** – die elf Kandidaten stehen unten in „Was er entscheidet“ und sind in den Phasen mit **(Karte?)**
  markiert. Ohne Ja wird die Zeilen-Variante gebaut oder der Baustein gelassen.
- **Keine Chatzeilen von SkyGlass.** Was die anderen als Chatzeile zeigen, wird Titel, kurze Einblendung oder Taste.
- **Ohne Vorlage wird nicht geraten.** Viele Bausteine brauchen den genauen Wortlaut vom Server:
  - *Menü*: er öffnet das Menü einmal in Toyota (dort schreibt „Menu copies“ mit – 80 Menüs liegen schon vor).
  - *Chat*: der Wortlaut steht meist schon in den Logs seiner Instanzen; ich suche ihn dort, bevor ich frage.
  - *Welt*: Blöcke, Partikel, Mobs eines Rätsels – `/sg dump nearby` an Ort und Stelle.
  Zu Beginn jeder Phase sage ich, welche Menüs fehlen. Was nicht vorliegt, rutscht in die nächste Phase statt geraten zu werden.
- Jede Phase endet mit Tests für die reine Logik, `CHANGELOG.md` unter `## Next`, je Einstellung genau ein Katalog-Eintrag, FPS-Blick
  (nichts pro Frame, was man merken kann).
- **Aufwand:** S = Stunden bis ein Tag, M = ein paar Tage, L = große Baustelle. Eine Phase ist auf etwa einen Arbeitsschritt geschnitten;
  die mit **L** sind größer.

## Die Phasen

### 1 – Schutz vor dem falschen Klick
**Stand 5.12.2026: gebaut** (`inventory/ClickGuards`, `data/ItemLock`, `inventory/Experiments.wrong`; im Spiel ungetestet). Gebaut:
wertvolle Items nicht an den NPC (Strg+Klick geht), Ausgrauen in Accessory Bag / Sack of Sacks / Potion Bag / Fishing Bag / Quiver und
von Soulbound in Handel und Auktion, Item-Sperre auch in „Create Auction“, Hotbar-Slot sperren (Strg+L), reifende Items mit zweitem
Rechtsklick, kein Pickaxe-Skill auf der eigenen Insel, Angel bricht keine Crops, falscher Experiment-Klick. **Offen, weil die Vorlage
fehlt:** Quick Craft mit Strg (Menü „Craft Item“), Inferno-Minion (Minion-Menü mit Brennstoff), Zorro's Cape (Chat-Zeile), Ausgrauen
im Salvage-Menü (Regel unbekannt).
**Nachtrag 5.12.2026 (Wunsch des Besitzers: „man soll traden können“):** im Handel mit einem Spieler hält SkyGlass keinen Klick mehr
zurück – weder Co-op Soulbound (geht an die Co-op) noch gesperrte Items oder gesperrte Hotbar-Slots; ausgegraut ist dort nur noch
„Soulbound“ (nur für dich), das Hypixel ohnehin ablehnt.

Das Teuerste zuerst: Fehler, die Items kosten. Fast alles geht ohne Vorlage.
- **Items, die man hier nicht anklicken soll:** in NPC-Verkauf, Salvage, Handel, Taschen ausgegraut, der Klick gesperrt (M).
- **Nicht verkaufen:** die Item-Sperre gilt auch für Auktionshaus, NPC-Shop und Handel (S). **Hotbar-Slot sperren** per Taste (S).
- **Wertvolle Verbrauchs-Items:** Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck, Rosewater Flask nicht aus Versehen benutzen (S).
- **Quick Craft:** selten Gebautes (Rüstung, Waffen) nur mit Strg+Klick (S). **Inferno-Minion:** kein Aufheben, solange teurer Brennstoff brennt (S, Menü).
- **Experimente:** der falsche Klick wird nicht gesendet (S). **Kein Pickaxe-Skill auf der eigenen Insel** (S).
- **Garden:** kein Ernten mit der Angel in der Hand; Belohnung nicht ohne Zorro's Cape abholen (S, Chat).

### 2 – Zahlen und Marken auf Slots
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`inventory/MenuNumbers`, gezeichnet von `gui/SlotText` und `inventory/SlotMarks`;
im Spiel ungetestet). Gebaut: Bestiary (Stufe je Familie, fertige Familien je Gebiet, Meilenstein; Kills bis zur nächsten und letzten
Stufe im Tooltip), SkyBlock Leveling (Level auf jeder Scheibe), freie Tuning-Punkte auf dem Stats-Tuning-Item (auch in Thaumaturgy),
volle Items im Sack (roter Rahmen). **Offen, weil die Aufzeichnung fehlt:** Attribut-Menü, Essence-Shop, Community Shop (nur die
Startseite liegt vor, nicht „Account & Profile Upgrades“), Garden-Menüs, Master Skull, Truffle, Teleport-Pad, Experimente (XP),
Power-Stone-Guide, SkyBlock-Guide / Level-Guide, `/tab`-Einstellungen, Hub-Auswahl, Museum, Toolkit, eine gespeicherte Tuning-Vorlage.
**Bewusst nicht gebaut:** „Summe aller Stats“ je Power in Thaumaturgy – eine Zahl aus Health + Crit Chance sagt nichts.

„Daten an Ort und Stelle“ in zwölf weiteren Menüs. Braucht je Menü eine Aufzeichnung; Bestiary, Community Shop, Pets, Skills, Sacks liegen vor.
- **Zahlen:** Bestiary-Stufe je Familie · Attribut-Stufe · Essence-Shop (Stufe, eigene Essence) · Community Shop · Garden (Meilensteine,
  Upgrades, Chips) · Master-Skull-Stufe · Stunden auf dem Truffle · Teleport-Pad-Nummer · Enchanting-XP in den Experimenten.
- **Marken:** Power-Stone-Guide (gelernt / fehlt, Preis) · SkyBlock-Guide und Level-Guide (offene Aufgaben) · `/tab`-Einstellungen
  (an grün, aus rot) · Hub-Auswahl (wie voll) · Museum-Kategorien (fertig grün) · volle Items im Sack · Werkzeuge, die im Toolkit liegen.
- **Bestiary-Menü:** Kills bis zur nächsten und zur letzten Stufe im Tooltip (M).
- **Thaumaturgy / Tuning:** Summen im Menü, gewählte Vorlage markiert (S).

### 3 – Mehr im Tooltip
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`data/ItemExtras`, über `data/PriceTooltip`; im Spiel ungetestet). Grundlage sind
echte Items aus den gespeicherten Inventaren (Cache). Gebaut: Personal Compactor / Deletor (was eingestellt ist, Deletor an/aus),
Hex-Code einer Rüstungsfarbe mit Farbquadrat, Moby-Duck (wie lange gehalten, etwa wie lange bis zur Entwicklung), Filet auf
Trophäenfischen (Magmafish und Wert; Tabelle aus dem SkyHanni-REPO, MIT), Focus-Taste (nur der Name, ohne Taste ab Werk).
**Fällt weg:** Stat-Zahlen in der Stat-Farbe – Hypixel färbt sie inzwischen selbst (in über 6.000 gespeicherten Zeilen geprüft).
**Bewusst nicht gebaut:** exotische Farbe benennen – Melon-Armor hat andere Farben als in der Item-Liste, das gäbe falsche Treffer.
**Offen, weil die Vorlage fehlt:** George (Preisliste), Wardrobe-Set-Preis (Menü), Fann, Agatha, Chocolate Shop, Anita (Menüs),
Bottle of Jyrre / Dark Cacao Truffle (ob sie auch `seconds_held` tragen), Wishing Compass und Pickonimbus (ein benutztes Stück),
Dye-Vorschau (ein Dye-Item), Wert-Aufschlüsselung als Fenster (eigener Schritt).

Eine Zeile je Baustein, alle S, die meisten ohne Vorlage.
- **Wert:** George zahlt für dieses Pet … · Filets und ihr Wert auf Trophäenfischen · Preis des Rüstungs-Sets im Wardrobe · Fann: Coins je XP ·
  Agatha-Coupons · Chocolate Shop · Anita (Medaillen).
- **Zustand:** wie lange ein reifendes Item schon liegt und noch braucht · Wishing Compass: Nutzungen übrig · Pickonimbus: Blöcke übrig als Balken ·
  Personal Compactor / Deletor: was eingestellt ist.
- **Farbe:** Hex-Code einer Rüstungsfarbe, exotische Farbe benannt, Dye-Vorschau in echter Farbe.
- **Lesbarkeit:** Stat-Zahlen in der Farbe des Stats · Taste „nur der Name“ (Focus) · Wert-Aufschlüsselung als Fenster auf Taste.

### 4 – Alltag: Balken, Effekte, kleine Bequemlichkeiten
**Stand 5.12.2026: der Teil ohne Vorlage ist gebaut** (im Spiel ungetestet): Köcher-Warnung (`combat/QuiverWarn`, unter 50, unter 10,
leer), Hand schwingt bei Rechtsklick-Fähigkeiten (`combat/AbilitySwing`, nur das Bild, nichts gesendet), Klick auf leere Füll-Scheiben
wird nicht gesendet (nicht in Experimenten und Harfe), `/bp -` und `/ec -` (`inventory/LastPage`), echte Uhrzeit als Scoreboard-Zeile,
Fullbright-Stärke als Regler. **Fällt weg:** zweite Wiki-Taste (Hypixel hat das offizielle Wiki im Juli 2026 geschlossen), Luft-Balken
(die Luftblasen von Minecraft bleiben ja stehen). **Offen, weil die Vorlage fehlt:** einzelne Trank-Effekte (Menü „Effects“), Flares
(wie sie im Spiel aussehen), Rüstungs-Stapel (Zeile der Aktionsleiste mit Crimson/Terror), Erinnerung Orb/Schirm, Ausrüstung im
Inventar (dafür will ich erst sein Ja zum Platz – es gibt keine freie Ecke). **Noch nicht gebaut:** Speed-Balken, Menü schließt beim
Inselwechsel, Zeit im Limbo, Liste der Einstellungs-Sicherungen; Warnung „stummer Erzähler“ ist unklar und bleibt liegen.
- **Köcher-Warnung** (S; die Zahl wird schon gelesen). **Speed-Balken, Luft-Balken** in den vorhandenen Balken (S).
- **Einzelne Trank-Effekte** mit Restzeit und Warnung vor Ablauf, als Scoreboard-Zeilen (M, Menü „Effects“).
- **Flares** in der Orb-Karte: Restzeit, Reichweite, Warnung (S–M). **Erinnerung „Orb / Schirm / Laterne setzen“** (S).
- **Rüstungs-Stapel** (Crimson, Terror) als Zahl bei den Balken (S). **Ausrüstung im normalen Inventar** (S–M).
- **Klein:** Menü schließt beim Inselwechsel · `/bp -` und `/ec -` öffnen die letzte Seite · echte Uhrzeit als Scoreboard-Zeile · Zeit im
  Limbo · zweite Wiki-Taste (offizielles Wiki) · Nachtsicht als Regler · Hand schwingt bei Fähigkeiten · Klick auf Füll-Scheiben tut nichts ·
  Warnung bei stummem Erzähler (kostet FPS) · Liste der Einstellungs-Sicherungen.

### 5 – Kampf: Lebensbalken und Bosse
**Stand 5.12.2026: Lebensbalken gebaut** (`combat/MobBars`, im Spiel ungetestet): Balken unter jedem Namen mit „x/y❤“, grün / gelb /
rot, nur in Sicht (Wände verdecken ihn), bis 24 Blöcke (einstellbar), höchstens die 40 nächsten; Zahl im Namen ausblendbar.
Dazu (auf Wunsch): Slayer-Miniboss-Balken oben unter der Boss-Karte (`SlayerHelper.miniBars`, die drei nächsten in 24 Blöcken).
**Offen, weil die Vorlage fehlt:** Boss-Karte für Drachen, Arachne, Magma Boss, Gebiets-Minibosse, Broodmother, Pests und Schaden pro
Sekunde (wie diese Bosse ihre Lebenspunkte zeigen – Namensschild oder Bossleiste – und ihre Chat-Zeilen beim Erscheinen und Sterben),
Countdown bis zum Wiederkommen, Arachne, Cocoon-Countdown, Runic/Corrupted-Markierung, Sven-Welpen. **Nicht gebaut:** Linie zum
Miniboss (durch Wände = ESP, gehört zu den gesperrten Soft-Cheats; die Minibosse leuchten dort schon), andere Mobs halb durchsichtig.
- **Lebensbalken über jedem Mob** aus dem Namensschild, Zahl im Namen ausblendbar (M) – die sichtbarste Lücke gegenüber Skyblocker.
- **Boss-Karte für alle Bosse:** Drachen, Arachne, Magma Boss, Gebiets-Minibosse, Broodmother, Pests – die vorhandene Karte, keine neue (M).
  Dazu **Schaden pro Sekunde** als Zeile (S–M).
- **Gebiets-Bosse:** Markierung und Countdown bis zum Wiederkommen; Arachne mit Keeper, Spawn-Countdown, Kill-Zeit (M, Chat).
- **Klein:** Linie zum Miniboss · Titel bei fremdem Miniboss in der Nähe · Namen der Quest-Mobs ausblenden · Cocoon-Countdown ·
  Runic / Corrupted / besondere Mobs markieren · Sven-Welpen ohne Namensschild · andere Mobs im Bosskampf halb durchsichtig (M).

### 6 – Slayer-Paket
**Stand 5.12.2026: der Teil ohne Vorlage ist gebaut** (im Spiel ungetestet): Items am Boden mit Name und Wert während einer Quest
(`combat/GroundItems`, nur in Sicht), nach dem Boss eine kurze Zeile mit der Taste für „/call maddox“ (Taste unter Keys), und zum
Einschalten: Geräusche des Bosskampfs aus, Enderman-Partikel im End weg, billige Drop-Zeilen (einfacher RARE DROP unter 100k) weg
(`combat/SlayerQuiet`). **Offen, weil die Vorlage fehlt:** RNG Meter (Menü), Maddox-Menü (Schutz und nicht abgeholte Belohnungen),
Blaze-Dolch und Feuergrube (Chat-Zeilen), Gummy-Bär, Tarantula unverwundbar. **Noch nicht gebaut:** falscher Slayer (welche Mobs auf
welcher Insel zählen – ohne sichere Liste baue ich keine Warnung, die falsch warnt), Kills je Mob-Art übrig (XP je Mob fehlt).
- **Falscher Slayer:** Warnung, wenn die Kills nicht für die Quest zählen oder keine läuft (S–M).
- **RNG Meter:** Bosse bis zum gewählten Item, Warnung ohne Auswahl, Auswahl im Menü markiert (S–M, Menü).
- **Blaze:** Dolch-Zustand auf der Boss-Karte, welcher Dolch jetzt, „falscher Dolch“-Zeilen weg, Feuergrube (S–M, Chat).
- **Maddox:** kein Start eines Slayers, der hier nicht spawnen kann; nicht abgeholte Belohnungen eingerahmt (S, Menü).
  Nach dem Boss **eine Taste ruft Maddox an** – als kurzer Titel „K: Maddox“, keine Chatzeile (S).
- **Ruhe:** Slayer-Geräusche stumm (Blaze, Spider, Wolf, Enderman) · Enderman-Partikel weg · billige Drop-Zeilen weg (S).
- **Klein:** Kills je Mob-Art übrig · Warnung ohne Gummy-Bär · Tarantula unverwundbar markiert · Item-Namen mit Preis am Boden (S–M).

### 7 – Garden I: Besucher
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`garden/Visitors`, `garden/VisitorChat`, Scoreboard in `board/BoardModules.garden`;
im Spiel ungetestet). Grundlage sind die Logs seiner Instanzen: „OFFER ACCEPTED with Xalx (UNCOMMON)“ mit dem REWARDS-Block, „… has
arrived on your Garden!“ und die Tab-Zeile „Next Visitor: Queue Full!“. Gebaut: nächster Besucher als Scoreboard-Zeile („Queue full“
gelb), Titel, wenn die Schlange voll wird, Einkaufsliste unter den Besuchern (aus den geöffneten Besucher-Menüs, mit Bestand; raus, wenn
der Besucher angenommen ist oder die Tab-Liste ihn nicht mehr nennt), „Coins per Garden XP“ in der Angebotskarte (die Karte fehlt auf
Ironman, wie bisher), Belohnungsblock als eine Chatzeile (Hover zeigt den Block), Sack-Taste über „Accept Offer“. **Annahmen, die ein
Menü bestätigen muss:** der Titel des Besucher-Menüs ist der Name des Besuchers; die Belohnung steht im Button als „+15 Garden
Experience“. **Offen, weil die Vorlage fehlt:** Name in der Farbe der Seltenheit (Besucher-Menü), Logbook-Summen (Logbook-Menü),
Besucher in der Welt markieren (`/sg dump nearby` am Schreibtisch), wie lange man die Menge selbst farmt (Rate je Crop).

Braucht die Besucher-Menüs und das Logbook.
- **Nächster Besucher** als Scoreboard-Zeile, Titel bei voller Schlange (S; die Tab-Liste hat die Zahl).
- **Einkaufsliste für alle wartenden Besucher** mit Bestand aus den Sacks **(Karte?)** – sonst als Zeilen im Garden-Teil des Scoreboards (M).
- **Angebot:** Coins je Garden-XP, Name in der Farbe der Seltenheit, wie lange man die Menge selbst farmt (S).
- **In der Welt:** Besucher markiert, deren Items man schon trägt, und neue (S–M).
- **Klein:** Logbook-Summen im Menü · Belohnungszeilen in einer Zeile · fehlende Items per Taste aus den Sacks (gibt es fürs Crafting schon).

### 8 – Garden II: Meilensteine und Jacob
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`garden/Crop`, `GardenData`, `CropMilestones`, `FarmCalc`, `JacobContest`; im Spiel
ungetestet). Daten: `data/garden.json` = Meilenstein-Stufen, Garden-XP und Besucher-Seltenheit aus `constants/Garden.json` der
SkyHanni-REPO (MIT, `garden.LICENSE.txt`). Gebaut: Zeit bis zum nächsten Meilenstein am Balken im Scoreboard und Titel 5 Sekunden
davor (aus der Tab-Zeile „Wheat 22: 54.3%“ – das Format ist aus der Demo-Tafel, nicht aus einer frischen Aufnahme), nach Jacobs
Contest ein Titel mit Blöcken und BPS (Chatzeilen „My contest has started!“ / „The Farming Contest is over!“ aus seinen Logs),
`/sg farm 5000 wheat` und `/sg farm 1h wheat`, Besucher in der Farbe ihrer Seltenheit (Rest aus Phase 7). **Nebenbei repariert:** die
Werkzeuge schreiben kein „Counter:“ mehr – Crops/h der Farming-Karte liest jetzt `farmed_cultivating` aus dem Werkzeug.
**Fällt weg:** Hoe-Level im Tooltip (Hypixel zeigt „Level 43 -> 44“ selbst), falscher Fungi-Cutter-Modus (der Mk. III hat keinen Modus
mehr). **Offen, weil die Vorlage fehlt:** Meilenstein-Menü (Stufen, bis Max, Schnitt), Garden-Level über 15 (Gesamt-XP aus dem
Schreibtisch-Menü), Jacobs Menü (nicht abgeholt, Uhrzeiten, Medaillen), Dicer-/Cropie-Zähler (keine Chatzeile in den Logs).
**Nicht gebaut:** beste Crops nach Zeit (wäre eine Karte – braucht sein Ja).

Braucht Garden-Daten (Meilenstein-Schwellen, Garden-XP: SkyHanni-REPO, MIT – Lizenztext mitliefern) und Jacobs Menü.
- **Meilensteine im Menü:** Stufe je Crop, Fortschritt bis Max, Schnitt (S–M). **Zeit bis zum nächsten** und Titel 5 Sekunden davor (S).
- **Garden-Level** mit den versteckten Stufen über 15 (S). **Beste Crops** nach Zeit bis zum Meilenstein **(Karte?)** (M).
- **Jacob:** Contests mit nicht abgeholter Belohnung markiert, Zeiten in deiner Uhrzeit, Fortune je Medaille, Medaillen-Farbe in der Liste (S–M).
  Nach dem Contest: Blöcke pro Sekunde und gesamt (S).
- **Zähler:** Dicer-Drops, Cropie / Squash / Fermento auf der Farming-Geldkarte (S, Chat). **Rechner** `/sg farm 5000 wheat` (S).
- **Hoe-Level** im Tooltip, Level-up-Ton stumm (S). **Falscher Fungi-Cutter-Modus** (S).

### 9 – Garden III: Schädlinge, Kompost, Plots
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`garden/GardenAlerts`, `garden/Pest`, Pest-ESP in `nav/GardenPests`, Zahl in
`gui/SlotText`, Maus in `mixin/EntityMixin`; im Spiel ungetestet). Grundlage: „YUCK! 3 ൠ Pest have spawned in Plot - 1!“ aus seinen
Logs, Tab-Zeilen „Cooldown“, „Full Traps“, „No Bait“, Composter „Time Left“, Vakuum-Lore „Vacuum Bag: 15,886 Pests“ und „Now Playing:
Slow and Groovy (Slug)“ aus seinen Items, Pest→Crop aus „pest_rare_drops“ der SkyHanni-REPO. Gebaut: Titel beim Spawn und „Last pests“
im Scoreboard, Titel vor Ende der Abklingzeit (10 s, einstellbar), Titel bei voller Falle / ohne Köder, Titel wenn der Composter unter
5 Minuten hat, Vinyl-Pest lila und Contest-Pests gold im Pest-ESP, Beutel-Zahl auf dem Vakuum, Maus langsamer mit Farm-Werkzeug (aus ab
Werk). **Fällt weg:** Hinweis, welches Material welche Pests anzieht (der Sprayonator sagt es selbst: „Attracts: Locust, Slug“).
**Offen, weil die Vorlage fehlt:** Vakuum stumm (Name des Geräuschs), Composter-Upgrades im Menü, Plot-Menü, Harvest Feast /
Atmospheric Filter, Greenhouse-Zyklus und Layout-Link. **Nicht gebaut:** Plot-Karte 5×5 (Karte – braucht sein Ja), Warnung vor dem
Bahnende (braucht seine Bahn-Grenzen).

- **Schädlinge:** Titel beim Spawn, Zeit seit dem letzten, Warnung vor Ende der Abklingzeit (S) · Pests des laufenden Contests in eigener
  Farbe (S) · Stereo Harmony: passende Pests und Vinyl markiert (S) · Fallen voll / ohne Köder (S) · Pests im Beutel als Zahl, Vakuum stumm (S).
- **Spray:** aktives Spray und Restzeit für den Plot, Hinweis welches Material welche Pests anzieht (S).
- **Kompost:** Preis und Stufe je Upgrade, Bezahlbares markiert, Zahlen im Menü, Titel wenn Stoff oder Brennstoff knapp wird (S–M, Menü).
- **Plots:** Preise und Zustand im Plot-Menü (S–M) · **Plot-Karte 5×5 mit Teleport neben dem Inventar (Karte?)** (M).
- **Beim Farmen:** Maus langsamer mit Farm-Werkzeug (S–M) · Warnung kurz vor dem Bahnende (M) · Harvest-Feast-Crops, Atmospheric Filter als Zeilen (S).
- **Greenhouse:** Wachstums-Zyklus, erntereif und gegossen markiert (M) · Layout aus einem Link als Geisterpflanzen (M).

### 10 – Märkte II
**Stand 5.12.2026: der Teil mit Vorlage ist gebaut** (`overlay/MarketHelpers`, Schalter „Trading helpers“, aus auf Ironman; im Spiel
ungetestet). Grundlage sind seine Menü-Aufnahmen in „Toyota 2“ (Create BIN Auction, Manage Auctions, Bazaar-Produktseite „Emerald ➜
Enchanted Emerald“ mit „Price per unit“, „Top Orders“, „Top Offers“). Gebaut: Lowest BIN − 1 in die Zwischenablage beim Einlegen in
„Create BIN Auction“ (der Preis-Rechner nimmt Strg+V), „Your purse buys“ und Buy Order statt Sofortkauf auf „Buy Instantly“, Sell Offer
statt Sofortverkauf auf „Sell Instantly“, Wert beider Seiten neben den Namen im Handelsfenster, Taste über einem Item → /bz oder /ahs.
**Offen, weil die Vorlage fehlt:** eigene Auktionen verkauft grün / abgelaufen rot (in der Aufnahme läuft die Auktion noch: „Ends in“),
Titel beim Überboten-Werden (keine Chatzeile in den Logs), Rest einer stornierten Order, eigene Orders im Orderbuch, Tageslimit,
„By:“-Zeile, Stonks- und Dark Auction. **Nicht gebaut:** eigene Mengen-Knöpfe am Schild und Max-Level-/Sterne-Filter der AH-Suche
(eigene Bedienelemente – erst nach seinem Blick auf das Bisherige), Einkaufsliste im Rezept-Panel (das Panel zeigt die Kosten schon).

Für Ironman ohne Nutzen – ein Haupt-Schalter „Trading helpers“, aus für Ironman-Profile.
- **Auktionshaus:** niedrigstes BIN minus 1 in die Zwischenablage beim Erstellen · eigene Auktionen verkauft grün, abgelaufen rot · Titel
  beim Überboten-Werden · Suche: nur Max-Level-Pets, Sterne-Filter (alle S).
- **Bazaar:** wie viele für den Geldbeutel · Unterschied Sofort-Verkauf zu Angebot · drei eigene Mengen-Knöpfe und „max“ am Schild ·
  Rest einer stornierten Order in die Zwischenablage · eigene Orders im Orderbuch markiert · Tageslimit · „By:“-Zeile ausblendbar (alle S).
- **Rezept:** Zutaten als Einkaufsliste mit Kosten im Rezept-Panel (S–M). **Taste über einem Item** öffnet Bazaar- oder AH-Suche (S).
- **Handel:** Wert beider Seiten im Handelsfenster (S–M). **Stonks Auction, Dark Auction:** Preis je Stonk, Countdown, Item-Name im Gewinn (S–M).

### 11 – Chat II
**Stand 5.12.2026: gebaut, was belegt ist** (`chat/RulesScreen`, `ChatRules`, `ShortCoins`, `WarpRetry`, `board/SbXp`, Filter in
`ChatFilter`; im Spiel ungetestet). Regeln als Fenster (Chat > Your chat rules): Text oder /Regex/, Wirkung ausblenden, **grau**, Titel,
**Action Bar**, Ton, ersetzen, überall oder nur auf der Insel, auf der man steht (auch `/sg rule gray|actionbar`). Neue Filter: Slayer-
Minibosse und Kill-Heal (Zeilen aus seinen Logs), Tode nur in der Nähe (32 Blöcke), [Sacks]-Zeilen mit eigenem Schalter. Lange Coin-
Zahlen kurz (aus ab Werk), Chat-Peek per Taste (gehalten), `/pt /pw /pk /pp`, `/sg calc`, alle Item-Namen nach `/bz` und `/ahs`, Warp
nach der Abklingzeit noch einmal („You may only use this command after 4s on the server!“, „Command Failed: This command is on
cooldown! Try again in about a second!“ aus seinen Logs, höchstens zweimal), SkyBlock-XP-Gewinn ein paar Sekunden im Scoreboard
(„+5 SkyBlock XP (HOTM Progression)“ – das Format kennt man aus SkyHannis Spiegelung in seinen Logs, die Action Bar selbst ist nicht
geloggt). **Offen:** Hub-Spam, Powder-Mining, Wintergeschenke, Trank-Zeilen, „rare crop“ (keine Zeilen in den Logs), Seltenheit an
Pet-Drops (keine Zeile), Spielerzeile zusammenstellen (M, nach seinem Blick), Kürzel für ein Wort in Befehlen.

- **Regeln als Fenster** statt nur per Befehl: Name, Text oder Regex, nur auf bestimmten Inseln; Wirkung ausblenden, ersetzen, **grau**,
  Titel, Action Bar, Ton (M). Ersetzt auch die „Wortliste, die Zeilen grau macht“.
- **Weitere Filter:** Hub-Spam, Powder-Mining, Wintergeschenke, Trank-Zeilen in einer Zeile, Sack-Zeilen mit eigenem Schalter, nur nahe Tode,
  Slayer-Miniboss-Zeilen, „rare crop“ (S, Chat aus den Logs).
- **Lesbarkeit:** lange Coin-Zahlen als 1,2M · Seltenheit an Pet-Drops · Spielerzeile zusammenstellen (Level, Emblem, Rang, Fraktion) (M) ·
  Chat-Peek auf Taste (S).
- **Befehle:** `/pt /pw /pk /pp` eingebaut · Warp-Befehle warten die Abklingzeit ab statt verloren zu gehen · `/sg calc` · mehr
  Tab-Vorschläge (alle Item-Namen nach `/ahs` und `/bz`) · Kürzel für ein Wort innerhalb eines Befehls (alle S).
- **SkyBlock-XP-Gewinn** als kurze Einblendung am Scoreboard (S).

### 12 – Mining III
**Stand 5.12.2026: gebaut, was belegt ist** (`mining/ShaftTimer`, `mining/Excavations`, Zeile in `chat/ChatBlocks`; im Spiel
ungetestet). Countdown bis zum Einsturz des Mineshaft-Eingangs im Scoreboard (in seinen Logs: 116 Mineshafts, „caved in“ 61–64 s nach
„Sending to Mineshaft...“, meist 62 s); Fossil-Excavator-Grabung als eine Chatzeile mit Wert minus Suspicious Scrap und Summe der
Sitzung (Block „EXCAVATION COMPLETE“ aus seinen Logs). **Gab es schon:** Zeit bis Kälte −100 (`mining/ColdMeter`). **Nicht gebaut:**
Art an die Party (wäre eine von SkyGlass gesendete Chatzeile – gegen die Regel), Zähler je Mineshaft-Art (die Art steht nirgends
lesbar). **Offen, weil die Vorlage fehlt:** Ticks je Block (Block-Stärken), Riss-Animation, Precision-Mining-Punkt (Partikel messen),
Flowstate, Pickobulus-Umriss, echte Powder je Truhe, stumme Geräusche (Namen der Sounds), Star Cult, Don Expresso, Hollows-Pass,
Nucleus-Zonen, Teppiche.

- **Fossil Excavator:** Profit je Grabung und Sitzung auf der Mining-Geldkarte, Glacite Powder als Zahl, Scrap per Taste aus den Sacks (M, Menü).
- **Mineshaft:** Countdown bis zum Einsturz und bis Kälte 100 als Scoreboard-Zeile · Art an die Party auf eigenem Schalter · Zähler seit
  jeder Art · Leichen-Verlauf als Liste (S–M).
- **Abbau:** Riss-Animation nach deiner echten Mining Speed (M) · Precision-Mining-Punkt eingerahmt (S–M, Partikel messen) · Flowstate:
  Serie, Timer, Bestwert (S–M) · Ticks je Block als Befehl (S).
- **Pickobulus:** Blöcke im Wirkbereich umrandet (soft); Anzahl und Powder **(Karte?)** – sonst eine Zeile unter dem Fadenkreuz (M).
- **Powder:** echter Gewinn je Truhe nach Multiplikatoren (S). **Stumm:** High Heat, Truhen, Metal Detector, Organ Donor (S).
- **Klein:** Fallen-Star-Cult-Countdown · Don Expresso voll · Crystal-Hollows-Pass · Zonen-Namen im Nucleus · Teppiche in Adern markiert (soft).

### 13 – Fishing II
**Stand 5.12.2026: gebaut, was belegt ist** (`fishing/FishingAlerts`, Zeilen in `SeaCreatures`, Items am Boden in `combat/GroundItems`;
im Spiel ungetestet). Köder aus dem letzten Hotbar-Slot („Active Bait: …“, wie der Köcher): Titel bei Wechsel, Warnung wenn leer.
Golden Fish: „weakened 2x“ an der vorhandenen Zeile („The Golden Fish escapes your hook but looks weakened.“ aus seinen Logs).
Titel bei eingesponnener Seekreatur („CAUGHT! You cocooned a …!“ aus seinen Logs, nur beim Angeln). Legion / Bobbin' Time: Spieler und
Bobber in 30 Blöcken als Zeile. Namen und Wert über Items am Boden auch beim Angeln. **Gab es schon:** Golden-Fish-Timer.
**Offen, weil die Vorlage fehlt:** Trophäen gesamt in Odgers Menü, Thunder Sparks, Lava wie Wasser, Banshee stumm (Sound-Name),
Chicken-Head-Timer (keine Zeile), Hotspot- und Wormhole-Löser (messen).

Skyblocker hat hier nichts, was fehlt; alles aus SkyHanni.
- **Köder:** Titel ohne Köder oder bei Wechsel (S; der Slot wird schon gelesen). **Golden Fish:** rechtzeitig auswerfen, wie schwach er ist (S).
- **Zahlen:** Trophäen gesamt in Odgers Menü · Legion / Bobbin' Time: wie viele zählen, als Scoreboard-Zeile (S).
- **In der Welt:** Thunder-Sparks markiert · Namen über Geangeltem am Boden · eingesponnene Seekreatur als Titel (S).
- **Aussehen:** Lava wie Wasser beim Lava-Angeln (S–M). **Stumm:** Banshee. **Timer:** Chicken Head (S).
- **Löser (messen im Spiel):** Hotspot aus den Radar-Partikeln, Wormhole (M je, erst nach Beobachtung).

### 14 – Foraging, Hunting, Galatea II
**Stand 5.12.2026: nur ein kleiner Teil gebaut** (`desert/PeltGuide`, Scoreboard Farming Islands; im Spiel ungetestet): Trevors Jagden
der Sitzung (Jagden, Pelze, Pelze/h, Tiere nach Seltenheit) als Zeilen, Taste „Call Trevor“. **Offen, weil die Vorlage fehlt:**
Moonglade Beacon (Stimm-Menü), Sweep-Stämme (Baum-Aufbau messen), Dark Monoliths (keine Zeile in den Logs), Fusions-Rezepte (keine
MIT-Daten gefunden – die SkyHanni-REPO hat keine), Attribut-Menü und Hunting Box (Menüs fehlen), Tempel (`/sg dump nearby` vor Ort),
Safari/Park (Rockmite, Invisibug, Kapseln, Frog Mask, Geräusche), Trevors Abklingzeit (Wortlaut fehlt), Theodolit-Ring.

- **Moonglade Beacon:** was im Stimm-Menü einzustellen ist, und wann er wieder bereit ist (M, Menü).
- **Sweep:** die Stämme, die der nächste Schlag mitnimmt, markiert (M). **Dark Monoliths:** Block, Titel, Drop-Zähler (S–M).
- **Shards:** Fusions-Rezepte und Ergebnis in der Maschine (M, Daten MIT) · Attribut-Menü: aus markiert, günstigste XP je Shard · im Hunting
  Box die aufwertbaren eingerahmt (S).
- **Tempel:** Forest Temple (Drehungen je Block), Desert Temple (Knopf-Reihenfolge, Statuen) – je M, brauchen `/sg dump nearby` vor Ort.
- **Safari / Park:** Rockmite-Hügel (soft) · Invisibug · Kapseln und Frost-Rand ausblenden · Frog-Mask-Region · Stumm: letzter Baum, Fusion Machine (S).
- **Trevor:** Abklingzeit, Quests, Tiere nach Seltenheit, Pelts pro Stunde als Zeilen; Theodolit-Radius als Ring; Taste ruft Trevor (S–M).

### 15 – Hoppity und Chocolate Factory
**Stand 5.12.2026: nur zwei kleine Punkte gebaut** (im Spiel ungetestet): Titel, wenn Hoppity anruft (Zeile „✆ Hoppity ✆“ nach dem Muster
von „✆ Elizabeth ✆“ in seinen Logs), Upgrade-Zeilen der Fabrik ausblendbar („Rabbit … has been promoted to [N] …“, „You will now produce
+N Chocolate per click!“, „Your Rabbit Barn capacity has been increased …“ aus seinen Logs). **Offen, weil die Vorlage fehlt:** alles mit
Menüs – Sammlung, Fabrik (Time Tower, Upgrade-Amortisation, Prestige, Hitman-Slots, Rangliste), Shop (Coins je Schokolade), Wächter.
Es ist gerade kein Frühling: die Menüs am besten im nächsten Frühling einmal in Toyota öffnen.

Hat jeder im Frühling; viel Menü-Text, also zuerst aufzeichnen (Sammlung, Fabrik, Shop).
- **Sammlung:** Hasen nach Herkunft markiert, erfüllt / nicht erfüllt, gefunden / fehlt, Summen (M, Daten MIT).
- **Eier:** Orte, an denen man schon eines fand, und was je Insel noch fehlt (M) · Zusammenfassung des Events auf der Eier-Karte (M).
- **Fabrik:** Time Tower bereit / voll / endet als Titel · wann sich ein Upgrade bezahlt · Schokolade bis zum Prestige · Hitman-Slots,
  Streuner, Ranglistenplatz als Zeilen (S–M).
- **Wächter:** nicht ohne Mythic-Hasen, Cookie oder Mixin öffnen · Fabrik bleibt offen, solange Streuner aktiv sind (S).
- **Klein:** Titel wenn Hoppity anruft · Shop-Erinnerung jedes Jahr · Coins je Schokolade im Shop · Upgrade-Zeilen weg (S).

### 16 – Kalender und Feste
**Stand 5.12.2026: zwei kleine Teile gebaut** (im Spiel ungetestet): Erinnerungen zusätzlich einige Minuten vorher (eine zweite
Vorlaufzeit für alle Events) und mit Ton; Diana: Warnung, wenn der Spaten ohne Griffin benutzt wird (Pet aus der Tab-Liste).
**Korrektur zum Plan:** die Wahl-Kandidaten werden nicht schon geholt – die Mayor-Daten haben nur den Mayor und den Minister.
**Offen, weil die Vorlage fehlt:** kommende Events im Kalender-Menü, Wahl-Kandidaten, Oringo-Pet, Inquisitor-Zeit, Winter
(Beschenkte, Frozen-Treasure-Profit, Reindrake), Jerry, Spook-Rätsel, Carnival, Sammler-Listen.

- **Erinnerungen:** je Event mehrere Vorlaufzeiten und ein Ton (S). **Kommende Events** mit „beginnt in“ **(Karte?)** – sonst Zeilen im Kalender-Menü (S–M).
- **Wahl:** Kandidaten mit Perks im Kalender (S–M; die Daten werden schon geholt). **Oringo:** welches Pet beim nächsten Zoo (S).
- **Diana:** Warnung ohne Griffin · Zeit bis ein Inquisitor verschwindet (S).
- **Winter:** Spieler, die man noch nicht beschenkt hat · Zähler · Frozen-Treasure-Profit · Reindrake-Warp als Titel (M).
- **Jerry:** eigener Jerry mit Linie, Timer für den nächsten versteckten (S). **Spook:** Antworten der Rätsel **gezeigt, nie gesendet**, Angst-Timer (S–M).
- **Carnival:** goldene Fische, Zombie-Shootout-Lampen und -Zombies markiert (soft), Ticket-Erinnerung (S–M).
- **Sammler:** New-Year-Cake-Liste (fehlt grün, hast du rot) · Century-Raffle-Marken · Jahres-Events (Shiny Orb, ~~Beach Ball~~ fertig 27.12.2026, Hexen-Eintopf) nur im jeweiligen Jahr (S–M).

### 17 – Crimson Isle und The End
**Stand 5.12.2026: nur ein Baustein gebaut** (im Spiel ungetestet): Zealot Bruiser leuchtet in eigener Farbe (orange-rot). **Offen, weil die
Vorlage fehlt:** Dojo (sieben Prüfungen, `/sg dump nearby` je Prüfung), Crimson-Minibosse mit Countdown (Respawn-Zeilen), Quest-Items
aus den Sacks (Town-Board-Menü), Ashfang, Sulphur/Trefferboxen, Nebel, Ender Nodes (Partikel messen), Endstone Protector (Orte),
Drachen-Gewicht (der Block in seinen Logs nennt nur „Your Damage: … (Position #16)“, keine Gewichtung), Draconic Altar.

- **Dojo:** Hilfe in den sieben Prüfungen (Force, Stamina, Mastery, Discipline, Swiftness, Control, Tenacity) – sieben kleine Bausteine,
  je mit `/sg dump nearby` aus der Prüfung (M–L).
- **Crimson:** Minibosse mit Countdown auf dem Reputation-HUD (S–M) · Quest-Items per Taste aus den Sacks (S) · Ashfang-Kampf (M, beobachten) ·
  Sulphur-Block, Trefferboxen von Exes / Wais / Zees (S) · weiterer Nebel (S).
- **End:** Ender Nodes markiert (soft) und ihr Profit (S–M) · Endstone Protector: Stufe und Ort (S–M) · Drachen: Gewicht als Scoreboard-Zeile,
  Loot gegen gelegte Augen (M) · Draconic Altar (S–M) · Zealots mit Truhe und Bruiser in eigener Farbe (S).

### 18 – Nur für dich: Aussehen und Schnellknöpfe
Alles lokal, sieht nur der Spieler selbst.
- **Items:** eigener Name in Farbe oder Verlauf · eigene Rüstungsfarbe oder echtes Dye · Farbverlauf über Zeit · Trims · anderer Kopf ·
  anderes Modell, Glanz an / aus – in **einem** Fenster mit der Spielerfigur (zusammen M–L).
- **Schnellknöpfe:** bis 14 eigene Knöpfe am Inventar mit Icon, Befehl und Menü, in dem sie leuchten – statt der festen acht (M).
- **Andere Spieler:** markierte Spieler (leuchten, im Chat hervorgehoben, Hinweis beim Betreten der Lobby) · Party-Umriss · Rüstung oder
  Helme ausblenden (S–M). **Fallen gelassene Items** leuchten (S).
- **Optional, groß:** Menüs als Rad um die Maus (Fast Travel, Storage, Wardrobe …) – M–L, nur auf Wunsch.

### 19 – Rift
26 Bausteine aus SkyHanni, 6 aus Skyblocker; fast alle brauchen Beobachtung vor Ort. Nur bauen, wenn er Rift spielt.
- **Zeit:** Restzeit mit Maximum und jedem Gewinn / Verlust als Scoreboard-Zeile (S). **Guide:** offene Aufgaben markiert (S).
- **Warnungen:** Shy, Volt, „Melone essen“ im Bloodfiend-Kampf (S). **Löser:** Kloon-Hacking, Wilted Berberis, Schlangen der Living Cave (S–M).
- **Markierungen:** Larven und Odonatas, Vermin, Splatter-Herzen, fliegende Motes, Effigien mit Wiederkehr, Blobbercysts (S je, soft).
- **Kämpfe:** Bacte (Phase, Tentakel), Sun Gecko (Combo) auf der Boss-Karte; Vampire: Killer Spring, Blood Ichor (S–M).
- **Motes:** Preis mit Burger-Bonus, Wert einer Truhe (S). **Timite, Living Metal, Ubik's Cube, Punchcard** (S–M).
- **Mirrorverse:** vier Räume mit festen Lösungen (L) – zuletzt.

### 20 – Die großen Brocken
Jeder davon ist eine eigene Entscheidung; ohne Ja bleibt er liegen.
- **Farming Fortune aufgeschlüsselt** nach Quelle, als Fenster (L). **Skill-Fortschritt:** eigene Ziele, Stufen über dem Maximum (M).
- **Bingo:** Ziele als Liste beim Spielen **(Karte?)**, Rang im Menü, Minion-Bauhilfe **(Karte?)** (L) – nur wenn er Bingo spielt.
- **Crafting:** „Was kann ich bauen“ **(Karte?)**, Supercraft-Mengen, Wächter „kaufen wäre billiger“, Inventar aus dem Sack füllen (M).
- **Menü-Helfer:** Taming (billigstes Pet fürs nächste Level), Essence-Shop bis Max, City Project, Museum sortieren und filtern,
  Minion-Extras, Korallen-NPC, Brewing Stand, Insel-Beacon (je S–M).
- **Tab-Liste:** Spieler sortieren (Freunde, Party, Level) (M). **Item-Liste** kennt auch NPCs, Mobs, Kat-Upgrades (M).
- **Summons:** Namen der Seelen, eigene markiert, Lebensliste **(Karte?)** (M). **Carry-Tracker** (M, Nische).
- **Mit Entscheidung:** Profil-Betrachter `/pv` (L, über seinen Worker), Discord-Status (M, Bibliothek in der Jar).

## Was er entscheidet

**Neue HUD-Karten** – je Zeile Ja oder Nein, sonst baue ich die Zeilen-Variante:

| Karte | Phase | Ohne Karte |
|---|---|---|
| Einkaufsliste aller Besucher | 7 | Zeilen im Garden-Teil des Scoreboards |
| Beste Crops | 8 | entfällt |
| Plot-Karte mit Teleport | 9 | bleibt bei der Taste „infizierter Plot“ |
| Pickobulus-Anzeige | 12 | Zeile unter dem Fadenkreuz |
| Kommende Events | 16 | Zeilen im Kalender-Menü |
| Bingo-Karte | 20 | entfällt |
| Minion-Bauhilfe | 20 | Zeilen im Crafting-Menü |
| Was kann ich bauen | 20 | entfällt |
| Lebensliste der Summons | 20 | Scoreboard-Zeilen |
| Freier Text auf dem HUD | – | nicht geplant |
| Alle Skills auf einmal / Tab-Widgets aufs HUD | – | nicht geplant („keine 1000 HUDs“) |

**Grenzfälle „spielt das für den Spieler?“** – ohne sein Ja baue ich sie nicht:
- Klick irgendwo = „Ja“ auf eine Chat-Frage (Trevor) · ein Klick wird zum Shift-Klick (Equipment, Brewing) · Zahlentasten für die Harfe ·
  Tasten nur mit Farm-Werkzeug in der Hand · Party-Befehle `!warp`, `!pt`, die der Client für andere ausführt · Leichen-Koordinaten an die Party.
- Fest ausgeschlossen bleibt alles, was von selbst sendet oder klickt (Auto-Annehmen, Antworten selbst senden, Auto-Teilen).

**Ob überhaupt:** Rift (Phase 19) · Bingo (in 20) · Profil-Betrachter und Discord-Status (in 20) · Menüs als Rad (in 18).

## Reihenfolge und Umfang

Die Reihenfolge geht nach „was vermisst ein Spieler jeden Tag“ und danach, was ohne Vorlage baubar ist: 1–6 treffen jeden, 7–9 den
Garden, 10–11 Handel und Chat, 12–14 die Skills, 15–17 Events und Inseln, 18–20 Kür und große Brocken. Jede Phase kann vorgezogen werden.

Grob gezählt: rund 300 Bausteine, davon etwa 220 S, 65 M, 10 L. Die meisten S sind eine Zeile im Tooltip, eine Zahl oder ein Titel –
aber fast jede braucht den echten Wortlaut. **Das Tempo bestimmt deshalb, wie schnell die Menüs und Chat-Zeilen vorliegen, nicht das Bauen.**
