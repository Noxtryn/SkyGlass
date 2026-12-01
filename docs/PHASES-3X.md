# SkyGlass 3.x – 20 Phasen: was SkyHanni und Skyblocker haben und SkyGlass noch fehlt

Stand 1.12.2026, SkyGlass 3.2 (Test-Build). Wunsch des Besitzers: „Plane Phasen 1–20, viele Features auf einmal; du machst Phase 1,
und wenn fertig, fragst du nur ‚Phase 2?‘ – ich sage ja und du machst Phase 2.“ Grundlage: `docs/GAP-LIST.md` (Stand 1.56.3,
veraltet), per Stichwort gegen den heutigen Code geprüft. **Zu Beginn jeder Phase wird jeder Punkt noch einmal im Code geprüft** –
was schon da ist, fällt raus.

**Regeln, die bleiben:** keine Dungeons, kein Kuudra, nichts zu Rancher's Boots; keine neuen HUD-Karten (Tooltip-Zeilen, Zahlen auf
Slots, Board-/Tab-Zeilen, Wegpunkte in der Welt, vorhandene Karten erweitern); FPS zuerst; nichts Automatisches; Ironman-tauglich
(BZ/AH-Helfer bleiben weg); eigener Code, Daten nur aus MIT-Quellen mit Lizenztext.

**„Dump“** = die Funktion liest Menü-, Lore- oder Chat-Texte, deren genaue Form erst vom echten Server geholt werden muss
(Strg+Shift+D im Menü, `/sg board dump`, Screenshot). Ohne Dump wird der Punkt nicht gebaut – geraten wäre er falsch. Fehlt der Dump,
wenn die Phase dran ist, werden ihre Punkte ohne Dump gebaut und die anderen wandern in Phase 20.

| # | Phase | Inhalt | Braucht | Stand |
|---|---|---|---|---|
| 1 | **Orte und Regeln** | Enigma Souls im Rift (`/sg enigma`) · Orte von Hoppitys Eiern je Insel (`/sg eggs`) · eigene Chat-Regeln (`/sg rule hide / title / sound / replace`) · Reichweite von Gyrokinetic Wand und Fire Veil als Ring | – | ✔ gebaut 1.12., im Spiel ungetestet |
| 2 | **Chat I** | Chat-Suche im Glas-Chat · Zeitstempel beim Hovern · Chat-Regeln als Liste in der Einstellungen-App · Party-Klickleiste (Transfer, Warp, Kick, Allinvite – je ein Klick) · markierte Spieler (Chat und Welt) · Wörter-Sperrliste | – | offen |
| 3 | **Kampf I** | Lebensbalken über Mobs (aus dem Namensschild, nur in ESP-Reichweite) · Boss-Leben, DPS und Zeit bis Kill für jeden Boss auf der vorhandenen Boss-Karte · eigene Summons markieren · unwichtige Mob-Namen ausblenden (FPS) | – (Namensschild-Form ist bekannt; Bosse: Screenshot hilft) | offen |
| 4 | **Leisten und Anzeigen** | Leisten für Speed und Absorption · echte Uhrzeit und Limbo-Zeit als Board-Zeile · Pfeilgift-Warnung · Discord Rich Presence (aus, lokal) · `/sg price <Item>` | – | offen |
| 5 | **Hoppity und Chocolate II** | Ei-Ortung über die Spur des Egglocators · „Upgrade verfügbar“ und Time-Tower-Ende · Hitman-Kosten · Kollektion: fehlende Hasen · Resident-Hasen je Insel | Dump: Chocolate-Factory-Menü, Egglocator-Partikel | offen |
| 6 | **Rift I** | Blood-Effigy-Orte · Larven, Odonata, Blobbercysten, Vermin hervorheben · Motes-Orbs · Living-Metal-Fortschritt · Ubik-Würfel-Timer · Agaricus-Countdown · Volt-Crux-Warnung | Daten: SkyHanni-REPO prüfen; Screenshots der Mobs | offen |
| 7 | **Rift II** | Mirrorverse: Tanzraum, Lava-Labyrinth, Upside-Down- und Laser-Parkour als Wege · Kloon-Hacking-Löser · McGrubber-Stacks · Transfer-Truhe: nicht Übertragbares abdunkeln | Spielfakten (Wege selbst messen), Dump: Kloon-Menü | offen |
| 8 | **Menü-Zahlen I** | Bestiary-Menü: Kills bis zur nächsten Stufe als Slot-Zahl · RNG-Meter-Menü: Fortschritt %, gewähltes Item, Rest-XP · Maddox: nicht abgeholte Belohnungen · SkyBlock-Guide: offene Aufgaben | Dump: Bestiary, RNG Meter, Maddox, SkyBlock-Guide | offen |
| 9 | **Items I** | Evolving Items (Zeit / Fortschritt im Tooltip) · Kat-Upgrade-Kosten · George-Preis für Pets · Kompaktor- und Deletor-Vorschau · Power Stones bei Maxwell: fehlende | Dump: Kat, George, Maxwell, ein Evolving Item, ein Kompaktor | offen |
| 10 | **Items II** | Wert-Aufschlüsselung vollständig (Sterne, Reforge, Gems) · Wardrobe-Set-Wert · Stat-Zahlen farbig, Sterne als Zahl · leere Bonzo-/Spirit-Maske markieren · Accessory-Tooltip „fehlt / kein Upgrade“ | – | offen |
| 11 | **Insel und Minions** | Hopper: Coins pro Tag, zuletzt geleert · „Minion voll“ · craftbare Minions aus dem Bestand · Minion-Name mit Stufe · Skill-XP aus dem Lager · Teleport-Pad-Namen · Beacon-Power | Dump: Minion-Menü mit Hopper, Beacon-Menü | offen |
| 12 | **Garden I** | Farming Fortune echt mit Aufschlüsselung · Coins pro Stunde beim Farmen (NPC) · Jacob: Crops/FF je Medaille, Kontest-Statistik · Garden-Level · Anita-Medaillen-Shop | Dump: Stats-Menü, Jacob-Menü | offen |
| 13 | **Garden II** | Greenhouse: Wachstum, Ernte, Wasser, Mutationen · DNA-Analyser- und Phantomleaf-Löser · Stereo Harmony / Vinyl · Composter-Upgrade-Kosten · Pest-Trap voll | Dump: Greenhouse, DNA-Analyser, Composter-Upgrades | offen |
| 14 | **Crimson Isle I** | Daily Quests und Reputation als Board-Zeilen (Ziel, Ort, Item) · Quest-Items aus dem Sack (ein Klick) · Miniboss-Respawn-Timer · Rescue-Mission-Wegpunkte | Dump: Quest-Board beider Fraktionen | offen |
| 15 | **Crimson Isle II** | Dojo-Hilfen je Prüfung + Rang · Matriarch · Ashfang · Interaktion mit Spielern im Kampf blocken · Sulphur-Skitter-Box | Dump / Screenshot je Dojo-Prüfung | offen |
| 16 | **Fishing-Reste** | Thunder-Sparks hervorheben · Köder-Anzeige und -Warnung · seltene Seekreatur an die Party teilen (ein Klick) · Odger-Gesamtzahl · Cocoon-Warnung · Shark-Zähler · Hotspot-Richtung | – (Formate großteils im SkyHanni-REPO, MIT) | offen |
| 17 | **Events I** | Carnival: Ticket-Erinnerung, Zombie Shootout, Catch a Fish, Fruit Digging · Century Cake / Raffle-Aufgaben · New-Year-Cakes (fehlende Jahre) | Dump während des Events | offen |
| 18 | **Events II** | Spooky: Primal Fear (Timer, Löser), Trick-or-Treat · Jerry: Geschenke-Tracker, Reindrake, Jerries hervorheben · Bingo-Karte mit Tipps aus SkyGlass AI | Dump während des Events | offen |
| 19 | **Mining, Foraging, Spider, End – Reste** | Precision Mining, Flowstate · Fossil-Profit · Star Cult / Fallen Star · Pickobulus-Vorschau · Blockstärke · Galatea: Tempel-Rätsel, Sweep-Overlay, Rockmite/Snoozle/Gemzie · Spider's Den: Relics, Arachne-Timer · End: Protector-Ort, Drachen-Gewicht · Slayer: Blaze-Dolch, Yang-Glyphen, Boss-Sounds stumm | Daten: SkyHanni-REPO prüfen; einzelne Dumps | offen |
| 20 | **Abschluss** | Alles, was auf einen Dump gewartet hat · Item-Anpassung (Name, Farbe, Glint – lokal) · Config-Sicherung · jede neue Funktion in der Einstellungen-App prüfen · `docs/GAP-LIST.md` neu schreiben · Changelog, README, Webseite | – | offen |

## So läuft es

- Nach jeder Phase: Changelog unter „Next“, bauen, in beide Instanzen installieren, ehrlich sagen, was ungetestet ist – und fragen:
  **„Phase N+1?“** Der Besitzer sagt ja, dann wird sie gebaut.
- Phasen 2, 3, 4, 10 und 16 brauchen keinen Dump – sie gehen sofort. Für 5–9, 11–15, 17–19 hilft ein Abend, an dem der Besitzer
  diese Menüs einmal mit Strg+Shift+D öffnet: Bestiary, RNG Meter (Maddox), SkyBlock-Guide, Kat, George, Maxwell, ein Minion mit
  Hopper, Beacon, Stats, Jacob, Greenhouse, Composter-Upgrades, Chocolate Factory, das Crimson-Quest-Board.
- Kein Release von selbst: die Version bleibt, bis der Besitzer hochzählt.

## Nie (Projektregel)

Party-Chat-Befehle auf fremde Nachrichten, Auto-Reparty, mehrere Befehle auf eine Taste, Klickart umdeuten, Dienste, die Daten des
Spielers an fremde Server geben (Farming-Leaderboard, Profile Viewer mit fremdem Schlüssel).
