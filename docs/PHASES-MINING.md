# Mining ab HotM 7: Glacite Tunnels und Mineshafts in 5 Phasen (Plan, 15.12.2026)

**28.12.2026 – Gemstone sound:** Unter „While you mine“ schaltbar. Beim Abbau eines Edelsteins in den Crystal Hollows, Glacite Tunnels und Mineshafts kommt zum Glasbruch ein kurzer, tiefer Kick mit gedämpftem Nachklang. Der Mono-Effekt aus `tools/dev/tones.py` dauert 140 ms und folgt der Lautstärke für SkyGlass-Sounds und der Blocklautstärke. `Tones.gemstone` spielt ihn am Block, auch bei ausgeblendeten Partikeln. `BreakTimer` erkennt zusätzlich den Wechsel zu Luft oder Bedrock. Beide Meldungen für denselben Block lösen innerhalb von 250 ms nur einen Effekt aus.

Wunsch des Besitzers (15.12.2026): die anderen Mining-Mods durchsehen und „einen kompletten Sprint“ planen, der Mining in den Glacite Tunnels und
Mineshafts verbessert – Qualität, FPS, neue Funktionen, Vollständigkeit, Design. Fünf Phasen; jede endet mit 1 bis 5 fertigen Verbesserungen und einer
Jar in seiner Instanz. Er startet das Spiel neu und sagt „nächste Phase“.

## Grundlage

**Gelesen am 15.12.2026, nur Feature-Listen, kein Code** (Regel 1 in `CLAUDE.md`):

| Mod | Quelle | Was sie beim Glacite-Mining hat |
|---|---|---|
| SkyHanni | `docs/FEATURES.md` | Fossil-Solver, Excavation-Profit (gesamt und je Grabung), Corpse-Profit und -Tracker, Kälte-Textur, Pity-Anzeige, Einsturz-Timer, Tunnel-Karte, Corpse-/Eingang-Orte, „alle gefunden“, Precision Mining, Flowstate, Blockstärke, Mineshaft im Party-Chat, Ascension Rope aus dem Sack |
| Skyblocker | `FEATURES.md` | Kälte, Corpse Finder, Corpse-Profit, Fossil-Solver, Commission- und Powder-HUD, Pickobulus Helper |
| SkyOcean | `README.md` | Mineshaft-Titel und -Ansage, Pity beim Fund, alle möglichen Corpse-Orte, Anzahl der Schlüssel, Commission-Fortschritt am Item |
| MiningQOL | `README.md` | Corpse ESP, Gemstone-Profit, Efficient-Miner-Anzeige, Abklingzeit der Spitzhacken-Fähigkeit, Glasscheiben verbinden sich wie in 1.8 |
| blueminingclues | `README.md` | nennt keine einzelnen Funktionen |

**Spielregeln:** Hypixel SkyBlock Wiki, Seiten „Glacite Mineshafts“, „Frozen Corpses“, „Cold“ (15.12.2026). Nur Fakten: Pity je Block (Mithril 2 …
Onyx 10, Spread und Pickobulus halb), Portal 30 s offen, Kälte alle 5 s × (1 + Cold Resistance / 100) / (1 + 0,25 je 150 s im Mineshaft), Bonus beim Verlassen
1.000 + 500 je Scrap + 250 je Leiche + 10 je Kälte.

**Aus seinen Logs** (9 Mineshafts): „WOW! You found a Glacite Mineshaft portal!“ und „MINESHAFT! A Mineshaft portal spawned nearby!“ kommen zusammen; „Sending to
Mineshaft...“, „MINESHAFT MODIFIERS!“, „MAYHEM! …“, „BRRR! …“, „BYE! You got a +1,600 Glacite Powder and +500 HOTM Exp bonus …“ (= 1.000 + ein Scrap + 10
Kälte: die Formel passt), „Your Pickobulus destroyed 83 blocks!“, „Your Pickaxe ability is on cooldown for 6s.“.

**Was SkyGlass schon hat:** Commission-Karte und -Guide, Mineshaft-Titel, Umrisse (Mobs, Leichen mit Schlüssel, Fossilien, Eingang), Corpse-Profit, Kälte, Pity
mit Restzeit, Einsturz-Timer, Fossil-Solver, Erz-ESP, Break-Timer, Pristine-Karte, `/sg goto`.

## Regeln für diesen Sprint

- **Keine neue HUD-Karte** (seine Regel). Neues kommt an vorhandene Stellen: Scoreboard-Zeilen, Commission-Karte, Mining-Karte, Beschriftung in der Welt, Tooltip.
- Beide Themes, `Effects` Minimal bleibt billig, ESP weg mit dem Block oder Mob, Durchsicht durch Wände nur mit offenem Schloss (`world/Soft`).
- Nichts klickt, zielt oder schreibt für ihn. Draußen bleibt deshalb: Click Lock, Lobby Finder, automatische Befehle.
- Ohne Aufnahme wird nicht geraten: Was einen unbekannten Text braucht, wartet auf eine Aufnahme oder entfällt, und das steht dann hier.
- Jede Phase endet mit: Tests der reinen Logik, `CHANGELOG.md`, Katalog und `default-config.json`, Build, Jar in die Instanz, Liste „im Spiel ungetestet“.

## Phase 1 – Tempo und Genauigkeit

Das Fundament: Was es gibt, ist schnell und stimmt.

1. **Commission-Guide:** die Ader mit dem kürzesten Laufweg, sofort ein Weg entlang der Tunnel (`mining/TunnelGuide`, `nav/Trail`, `IslandGraph.Ways`).
2. **Commission-Karte:** schneller, springt nicht zurück, DONE mit der Chatzeile.
3. **Kälte-Uhr nach den echten Regeln:** gemessen von Stufe zu Stufe, rechnet im Mineshaft mit, dass es alle 150 s um 25 % schneller kalt wird, und läuft
   sekundengenau herunter.
4. **Weg zu deinem Mineshaft-Portal:** Der Guide führt die 30 Sekunden lang zum Portal statt weiter zur Commission.
5. **FPS:** Portal- und Leichen-Suche nur so oft wie nötig.

**Fertig, wenn:** die Tests laufen und die Jar gebaut ist. **Er prüft:** Weg in den Tunneln, Kälte-Uhr gegen die echte Zeit, Weg zum Portal.

## Phase 2 – Der perfekte Mineshaft-Lauf

1. **Weg von Leiche zu Leiche:** die kürzeste Runde über alle, die du öffnen kannst; ohne Schlüssel wird ausgelassen. Danach zum Ausgang,
   außer du trägst ein Ascension Rope (es bringt dich von überall hinaus). Nur mit offenem Schloss, nicht im Streamer-Modus.
2. **„ALL CORPSES LOOTED“** einmal als Titel, aus dem Tab-Widget „Frozen Corpses“.
3. **Beim Betreten:** Unter dem Typ stehen deine Schlüssel („Tungsten 3 · Umber 0“) und, wenn keins da ist, „no Ascension Rope“.
4. **Bonus-Zeile auf dem Scoreboard:** was Verlassen gerade bringt („Leave now +1,850 Glacite“), geprüft gegen die „BYE!“-Zeile.
5. **Lauf auf der Mining-Karte:** Mineshafts der Session, Zeit je Lauf, Leichen, Scraps, Bonus.

## Phase 3 – Abbauen fühlt sich perfekt an

1. **Fähigkeit im Blick:** Restzeit der Spitzhacken-Fähigkeit als schmaler Ring am Fadenkreuz, zurückgesetzt beim Betreten eines Mineshafts (Log).
2. **Pickobulus-Vorschau:** welche Blöcke er trifft und wie viele zur Commission zählen. Erst die Reichweite messen („destroyed N blocks“), dann zeigen.
3. **Break-Timer, nächste Stufe:** merkt sich die Zeiten je Werkzeug und Mining Speed Boost, stimmt so ab dem ersten Block.
4. ~~Gemstone-Scheiben verbinden sich sauber~~ – entfällt: Nur das Bild zu ändern geht neben Sodium nicht sauber, und den Block selbst zu ändern
   verschiebt die Trefferfläche.
5. **Precision Mining und Flowstate:** nur mit Aufnahme der Partikel und der Anzeige.

## Phase 4 – Fossilien, Beute und Fortschritt

1. **Excavation-Profit** je Grabung und für die Session, auf der Mining-Karte; auf Ironman NPC-Wert.
2. **Fossil Excavator:** Glacite Powder als Zahl auf den Slots, der Solver rechnet mit den übrigen Zügen.
3. **Pity nach Block-Qualität:** was der Block vor dir bringt und wie viele davon noch fehlen; welcher Mineshaft-Typ dadurch wahrscheinlicher ist.
4. **Statistik der Mineshafts:** wie oft jeder Typ kam, wie lange her, Leichen je Art bis zum nächsten Meilenstein.
5. **Corpse- und Fossil-Beute** mit seltenen Funden nach Wert sortiert.

Braucht eine Aufnahme: eine ganze Grabung und das Menü der Corpse-Meilensteine.

## Phase 5 – Design und letzter Schliff

1. **Commission-Karte modern:** klarere Reihenfolge, das Ziel des Guides mit Entfernung, ruhigere Bewegung; Glassy und Classic.
2. **Ein Stil in der Welt:** Beschriftungen, Umrisse und Weg mit gemeinsamen Farben und Größen je Entfernung.
3. **Frost-Rand neu:** feiner, kein Element zu viel, lesbar auch bei -90.
4. **Einstellungen:** Die eigene Seite gibt es seit Phase 2 (Mining hatte über 60 Zeilen). Offen: ein Schalter für alles Empfohlene, kurze Erklärungen.
5. **FPS-Runde und Korrekturen:** messen mit `/sg debug`, alles beheben, was er in den Phasen 1 bis 4 gemeldet hat.

## Bewusst nicht

Click Lock, Lobby Finder, automatische Befehle (spielt für ihn) · Blockstärke als Befehl (der Break-Timer misst es) · Name Hider (nicht Mining) · Mineshaft-Ansage im
Party-Chat (sendet Nachrichten) · alle möglichen Leichen-Orte je Mineshaft (Daten nur in LGPL-Mods gefunden).

## Stand

- **Phase 1:** gebaut am 15.12.2026 (542 Tests ohne Fehler) und in seine Instanz gelegt; was neu ist, steht im `CHANGELOG.md` unter `## Next`.
  **Im Spiel ungetestet.** Die Store-Ausgabe wurde dabei nicht gebaut.
- **Phase 2:** gebaut am 15.12.2026: `mining/ShaftRun` (Lauf, Bonus, Titel, Schlüssel), `mining/ShaftGuide` (Weg). **Im Spiel ungetestet.** Offen bleibt,
  ob ein 2x-Powder-Event den Bonus beim Verlassen ändert; die Karte zählt deshalb nur, was die „BYE!“-Zeile sagt.
- **Phase 3:** gebaut am 15.12.2026: `mining/PickaxeAbility` mit `AbilityClock` (Ring, gemessene Abklingzeit), `mining/Pickobulus` (Vorschau), `mining/BreakTimes`.
  **Im Spiel ungetestet.** Jeder Wurf schreibt eine Zeile „Pickobulus measured: …“ in `latest.log`; damit in Phase 4 Form und Mitte genau machen.
  Precision Mining und Flowstate warten weiter auf eine Aufnahme.
- **Phase 4:** gebaut am 15.12.2026 (562 Tests ohne Fehler): `mining/Excavations` (Grabungen auf der Karte), `mining/Finds` (beste Funde), `mining/PityBlock`
  (Zeile unter der Pity), `mining/ShaftStats` (`/sg mineshafts`, `mineshafts.json`), Solver mit Chisel-Ladungen. **Im Spiel ungetestet.** Gemessen: ein weniger
  wahrscheinliches Feld zu graben, um danach mehr zu wissen, kostet mehr Klicks; die Vorausschau entscheidet nur bei Gleichstand. Offen ohne Aufnahme:
  Leichen bis zum nächsten Meilenstein, der genaue Name des Glacite Powders auf den Feldern, Form und Mitte von Pickobulus (Phase 3).
- **Phase 5:** offen, auf sein „nächste Phase“.
